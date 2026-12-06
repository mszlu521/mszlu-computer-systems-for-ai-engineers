import socket
import struct
import sys
import time

MAX_FRAME_BYTES = 1024


def recv_exact(connection, size, deadline=None):
    chunks = bytearray()
    while len(chunks) < size:
        if deadline is not None:
            remaining = deadline - time.monotonic()
            if remaining <= 0:
                raise TimeoutError("frame read deadline exceeded")
            connection.settimeout(remaining)
        chunk = connection.recv(size - len(chunks))
        if not chunk:
            raise ConnectionError("peer closed before the frame was complete")
        chunks.extend(chunk)
    return bytes(chunks)


def read_frame(connection, deadline=None):
    header = recv_exact(connection, 4, deadline)
    size = struct.unpack(">I", header)[0]
    if not 1 <= size <= MAX_FRAME_BYTES:
        raise ValueError(f"frame length must be between 1 and {MAX_FRAME_BYTES} bytes")
    return recv_exact(connection, size, deadline).decode("utf-8", errors="strict")


def write_frame(connection, message):
    payload = message.encode("utf-8", errors="strict")
    if not 1 <= len(payload) <= MAX_FRAME_BYTES:
        raise ValueError(f"frame length must be between 1 and {MAX_FRAME_BYTES} bytes")
    connection.sendall(struct.pack(">I", len(payload)) + payload)


def serve_connection(connection):
    with connection:
        connection.settimeout(2)
        message = read_frame(connection, time.monotonic() + 2)
        connection.settimeout(2)
        write_frame(connection, message)


def main():
    port = int(sys.argv[1]) if len(sys.argv) > 1 else 18766
    with socket.create_server(("127.0.0.1", port)) as listener:
        listener.settimeout(0.5)
        print(f"listening on 127.0.0.1:{port}; press Ctrl+C to stop", flush=True)
        while True:
            try:
                connection, _ = listener.accept()
            except TimeoutError:
                continue
            try:
                serve_connection(connection)
            except (ConnectionError, OSError, UnicodeDecodeError, ValueError) as error:
                print(f"rejected TCP frame: {type(error).__name__}: {error}", file=sys.stderr, flush=True)


if __name__ == "__main__":
    try:
        main()
    except KeyboardInterrupt:
        pass
