import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.TimeUnit;

public final class TcpFrameServerTest {
    private TcpFrameServerTest() {}

    public static void main(String[] args) throws Exception {
        frameUsesUtf8ByteLengthAndBigEndianHeader();
        readerHandlesFragmentedWrites();
        readerHandlesGuaranteedOneByteReads();
        rejectsInvalidLengthsEncodingAndTruncation();
        loopbackServerEchoesFrame();
        tricklingBytesDoNotRenewReadDeadline();
        System.out.println("TcpFrameServerTest: all checks passed");
    }

    private static void frameUsesUtf8ByteLengthAndBigEndianHeader() throws IOException {
        var output = new ByteArrayOutputStream();
        TcpFrameServer.writeFrame(output, "工单😀");
        byte[] frame = output.toByteArray();
        int payloadLength = "工单😀".getBytes(StandardCharsets.UTF_8).length;
        check(ByteBuffer.wrap(frame, 0, 4).order(ByteOrder.BIG_ENDIAN).getInt() == payloadLength,
                "header stores UTF-8 byte count in big-endian order");
        check(TcpFrameServer.readFrame(new ByteArrayInputStream(frame)).equals("工单😀"), "UTF-8 payload round-trips");
    }

    private static void readerHandlesFragmentedWrites() throws Exception {
        try (var listener = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
             var client = new Socket("127.0.0.1", listener.getLocalPort());
             var accepted = listener.accept()) {
            byte[] frame = new byte[]{0, 0, 0, 7, 'c', 'a', 's', 'e', '-', '4', '2'};
            Thread writer = new Thread(() -> {
                try {
                    for (byte value : frame) {
                        client.getOutputStream().write(value);
                        client.getOutputStream().flush();
                    }
                } catch (IOException error) { throw new RuntimeException(error); }
            });
            writer.start();
            check(TcpFrameServer.readFrame(accepted.getInputStream()).equals("case-42"), "fragmented stream is reassembled");
            writer.join();
        }
    }

    private static void rejectsInvalidLengthsEncodingAndTruncation() {
        for (byte[] frame : new byte[][]{
                {0, 0, 0, 0}, {0, 0, 4, 1}, {0, 0, 0, 1, (byte) 0xff}, {0, 0, 0, 4, 'a'}
        }) {
            boolean rejected = false;
            try { TcpFrameServer.readFrame(new ByteArrayInputStream(frame)); }
            catch (IOException expected) { rejected = true; }
            check(rejected, "invalid frame rejected");
        }
    }

    private static void readerHandlesGuaranteedOneByteReads() throws IOException {
        var output = new ByteArrayOutputStream();
        TcpFrameServer.writeFrame(output, "工单😀");
        var input = new ByteArrayInputStream(output.toByteArray()) {
            @Override public synchronized int read(byte[] buffer, int offset, int length) {
                return super.read(buffer, offset, Math.min(length, 1));
            }
        };
        check(TcpFrameServer.readFrame(input).equals("工单😀"),
                "read loop must handle an input stream that returns only one byte per call");
    }

    private static void loopbackServerEchoesFrame() throws Exception {
        try (var listener = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
             var client = new Socket("127.0.0.1", listener.getLocalPort());
             var accepted = listener.accept()) {
            Thread worker = new Thread(() -> {
                try {
                    String message = TcpFrameServer.readFrame(accepted.getInputStream());
                    TcpFrameServer.writeFrame(accepted.getOutputStream(), message);
                } catch (IOException error) { throw new RuntimeException(error); }
            });
            worker.start();
            TcpFrameServer.writeFrame(client.getOutputStream(), "case-42");
            check(TcpFrameServer.readFrame(client.getInputStream()).equals("case-42"), "server echoes one frame");
            worker.join();
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void tricklingBytesDoNotRenewReadDeadline() throws Exception {
        try (var listener = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
             var client = new Socket("127.0.0.1", listener.getLocalPort());
             var accepted = listener.accept()) {
            Thread worker = new Thread(() -> TcpFrameServer.serve(accepted));
            worker.setDaemon(true);
            worker.start();
            long start = System.nanoTime();
            client.getOutputStream().write(new byte[]{0, 0, 0, 100});
            for (int i = 0; i < 6; i++) {
                try { client.getOutputStream().write('x'); }
                catch (IOException closedByServer) { break; }
                Thread.sleep(400);
            }
            worker.join(500);
            check(!worker.isAlive(), "new bytes must not renew the two-second read deadline");
            check(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start) < 3500,
                    "trickling client must be closed within the total deadline plus scheduling margin");
        }
    }
}
