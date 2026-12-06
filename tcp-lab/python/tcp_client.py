import socket
import struct
import sys

MAX_FRAME_BYTES = 1024


def read_exact(connection, size):
    data = bytearray()
    while len(data) < size:
        chunk = connection.recv(size - len(data))
        if not chunk:
            raise ConnectionError("server closed before returning a complete frame")
        data.extend(chunk)
    return bytes(data)


def exchange(port, message):
    payload = message.encode("utf-8")
    if not 1 <= len(payload) <= MAX_FRAME_BYTES:
        raise ValueError(f"message must encode to 1..{MAX_FRAME_BYTES} bytes")
    frame = struct.pack(">I", len(payload)) + payload
    with socket.create_connection(("127.0.0.1", port), timeout=2) as connection:
        connection.settimeout(2)
        for value in frame:
            connection.sendall(bytes((value,)))
        size = struct.unpack(">I", read_exact(connection, 4))[0]
        if not 1 <= size <= MAX_FRAME_BYTES:
            raise ValueError("server returned an invalid frame length")
        response = read_exact(connection, size).decode("utf-8", errors="strict")
    if response != message:
        raise ValueError("server response did not match the request")
    return len(payload), response


def main():
    port = int(sys.argv[1]) if len(sys.argv) > 1 else 18766
    message = sys.argv[2] if len(sys.argv) > 2 else "售后工单 T-001 😀"
    size, response = exchange(port, message)
    print(f"PASS utf8_bytes={size} response={response}")


if __name__ == "__main__":
    main()
