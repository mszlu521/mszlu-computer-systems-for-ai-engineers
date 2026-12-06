import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

public final class LocalHttpServer {
    private LocalHttpServer() {}

    public static void main(String[] args) throws IOException {
        int port = args.length == 0 ? 18765 : Integer.parseInt(args[0]);
        HttpServer server = createServer(
                new InetSocketAddress(InetAddress.getByName("127.0.0.1"), port));
        Runtime.getRuntime().addShutdownHook(new Thread(() -> server.stop(0)));
        server.start();
        System.out.printf("listening on http://127.0.0.1:%d; press Ctrl+C to stop%n", port);
    }

    static HttpServer createServer(InetSocketAddress address) throws IOException {
        return createServer(address, () -> {});
    }

    static HttpServer createServer(InetSocketAddress address, Runnable onSlowFinished) throws IOException {
        HttpServer server = HttpServer.create(address, 0);
        server.createContext("/", exchange -> {
            if ("GET".equals(exchange.getRequestMethod())
                    && "/slow".equals(exchange.getRequestURI().getPath())) {
                try {
                    Thread.sleep(500);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    exchange.sendResponseHeaders(503, -1);
                    exchange.close();
                    return;
                }
                onSlowFinished.run();
                System.err.println("slow stage=response-attempt");
                byte[] slowBody = "slow-finished\n".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, slowBody.length);
                try (var output = exchange.getResponseBody()) {
                    output.write(slowBody);
                } catch (IOException clientDisconnected) {
                    System.err.println("client disconnected before slow response completed");
                }
                return;
            }
            boolean health = "GET".equals(exchange.getRequestMethod())
                    && "/health".equals(exchange.getRequestURI().getPath());
            int status = health ? 200 : 404;
            byte[] body = (health ? "local-ok\n" : "not found\n").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
            exchange.sendResponseHeaders(status, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        return server;
    }
}
