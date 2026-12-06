import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.FilterInputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

public final class TcpFrameServer {
    static final int MAX_FRAME_BYTES = 1024;

    private TcpFrameServer() {}

    static String readFrame(InputStream input) throws IOException {
        byte[] header = readExact(input, 4);
        long size = Integer.toUnsignedLong(ByteBuffer.wrap(header).order(ByteOrder.BIG_ENDIAN).getInt());
        if (size < 1 || size > MAX_FRAME_BYTES) throw new IOException("frame length is outside 1..1024 bytes");
        byte[] payload = readExact(input, (int) size);
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(payload)).toString();
        } catch (CharacterCodingException invalidUtf8) {
            throw new IOException("frame payload is not valid UTF-8", invalidUtf8);
        }
    }

    static void writeFrame(OutputStream output, String message) throws IOException {
        byte[] payload = message.getBytes(StandardCharsets.UTF_8);
        if (payload.length < 1 || payload.length > MAX_FRAME_BYTES) {
            throw new IOException("frame length is outside 1..1024 bytes");
        }
        output.write(ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(payload.length).array());
        output.write(payload);
        output.flush();
    }

    private static byte[] readExact(InputStream input, int size) throws IOException {
        byte[] result = new byte[size];
        int offset = 0;
        while (offset < size) {
            int count = input.read(result, offset, size - offset);
            if (count < 0) throw new EOFException("peer closed before the frame was complete");
            if (count == 0) continue;
            offset += count;
        }
        return result;
    }

    static void serve(Socket socket) {
        try (socket) {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
            InputStream timed = new FilterInputStream(socket.getInputStream()) {
                @Override public int read(byte[] buffer, int offset, int length) throws IOException {
                    long remaining = deadline - System.nanoTime();
                    if (remaining <= 0) throw new SocketTimeoutException("frame read deadline exceeded");
                    // Round up: zero would disable SO_TIMEOUT, not request an immediate timeout.
                    socket.setSoTimeout((int) Math.max(1, (remaining + 999_999) / 1_000_000));
                    return super.read(buffer, offset, length);
                }
            };
            String message = readFrame(timed);
            writeFrame(socket.getOutputStream(), message);
        } catch (IOException error) {
            System.err.printf("rejected TCP frame: %s: %s%n", error.getClass().getSimpleName(), error.getMessage());
        }
    }

    public static void main(String[] args) throws IOException {
        int port = args.length == 0 ? 18766 : Integer.parseInt(args[0]);
        var listener = new ServerSocket(port, 50, InetAddress.getByName("127.0.0.1"));
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try { listener.close(); } catch (IOException ignored) {}
        }));
        try {
            System.out.printf("listening on %s; press Ctrl+C to stop%n", listener.getLocalSocketAddress());
            while (true) {
                Socket socket = listener.accept();
                Thread worker = new Thread(() -> serve(socket), "tcp-frame-client");
                worker.setDaemon(true);
                worker.start();
            }
        } finally {
            listener.close();
        }
    }
}
