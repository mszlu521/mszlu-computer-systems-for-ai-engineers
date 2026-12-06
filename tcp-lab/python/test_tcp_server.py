import socket
import struct
import threading
import unittest
import time
from unittest.mock import patch

from tcp_server import MAX_FRAME_BYTES, read_frame, recv_exact, serve_connection, write_frame


class TcpServerTest(unittest.TestCase):
    def test_read_deadline_decreases_after_fragment_instead_of_resetting(self):
        class Fragmented:
            def __init__(self): self.timeouts = []
            def settimeout(self, timeout): self.timeouts.append(timeout)
            def recv(self, count):
                return b"x"
        stream = Fragmented()
        with patch("tcp_server.time.monotonic", side_effect=[10.0, 10.4, 11.1]):
            self.assertEqual(recv_exact(stream, 2, 11.0), b"xx")
            self.assertEqual(len(stream.timeouts), 2)
            self.assertAlmostEqual(stream.timeouts[0], 1.0)
            self.assertAlmostEqual(stream.timeouts[1], 0.6)
            with self.assertRaises(TimeoutError):
                recv_exact(stream, 1, 11.0)

    def test_live_connection_deadline_is_not_extended_by_trickling_bytes(self):
        server_side, client = socket.socketpair()
        errors = []
        def serve():
            try:
                serve_connection(server_side)
            except TimeoutError as error:
                errors.append(error)
        worker = threading.Thread(target=serve, daemon=True)
        worker.start()
        start = time.monotonic()
        try:
            client.sendall(struct.pack(">I", 100))
            for _ in range(6):
                try:
                    client.sendall(b"x")
                except OSError:
                    break
                time.sleep(0.4)
            worker.join(timeout=0.5)
            self.assertFalse(worker.is_alive(), "new bytes must not renew the two-second deadline")
            self.assertEqual(len(errors), 1)
            self.assertLess(time.monotonic() - start, 3.5)
        finally:
            client.close()
            worker.join(timeout=3)

    def test_reads_a_frame_split_across_multiple_tcp_writes(self):
        left, right = socket.socketpair()
        payload = "工单😀".encode("utf-8")
        frame = struct.pack(">I", len(payload)) + payload

        def sender():
            for byte in frame:
                left.sendall(bytes([byte]))
            left.shutdown(socket.SHUT_WR)

        thread = threading.Thread(target=sender)
        thread.start()
        self.assertEqual(read_frame(right), "工单😀")
        thread.join(timeout=2)
        left.close()
        right.close()

    def test_write_frame_uses_utf8_byte_length_and_big_endian_header(self):
        left, right = socket.socketpair()
        write_frame(left, "工单")
        payload_size = len("工单".encode("utf-8"))
        self.assertEqual(right.recv(4), struct.pack(">I", payload_size))
        self.assertEqual(right.recv(payload_size), "工单".encode("utf-8"))
        left.close()
        right.close()

    def test_rejects_zero_oversized_invalid_utf8_and_truncated_frames(self):
        for frame in (
            struct.pack(">I", 0),
            struct.pack(">I", MAX_FRAME_BYTES + 1),
            struct.pack(">I", 1) + b"\xff",
            struct.pack(">I", 4) + b"ab",
        ):
            left, right = socket.socketpair()
            left.sendall(frame)
            left.shutdown(socket.SHUT_WR)
            with self.assertRaises((ValueError, UnicodeDecodeError, ConnectionError)):
                read_frame(right)
            left.close()
            right.close()

    def test_server_echoes_one_frame(self):
        server_side, client = socket.socketpair()
        worker = threading.Thread(target=serve_connection, args=(server_side,))
        worker.start()
        write_frame(client, "case-42")
        self.assertEqual(read_frame(client), "case-42")
        client.close()
        worker.join(timeout=2)
        self.assertFalse(worker.is_alive())


if __name__ == "__main__":
    unittest.main()
