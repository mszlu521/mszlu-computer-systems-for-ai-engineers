import com.sun.net.httpserver.HttpServer;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public final class LocalHttpServerTest {
    private LocalHttpServerTest() {}

    public static void main(String[] args) throws Exception {
        CountDownLatch slowFinished = new CountDownLatch(1);
        HttpServer server = LocalHttpServer.createServer(
                new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), slowFinished::countDown);
        server.start();
        try {
            int port = server.getAddress().getPort();
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
            HttpResponse<String> health = client.send(request(port, "/health", Duration.ofSeconds(5)),
                    HttpResponse.BodyHandlers.ofString());
            check(health.statusCode() == 200 && health.body().equals("local-ok\n"), "health contract");

            HttpResponse<String> missing = client.send(request(port, "/missing", Duration.ofSeconds(5)),
                    HttpResponse.BodyHandlers.ofString());
            check(missing.statusCode() == 404 && missing.body().equals("not found\n"), "404 contract");

            boolean timedOut = false;
            try {
                client.send(request(port, "/slow", Duration.ofMillis(100)), HttpResponse.BodyHandlers.ofString());
            } catch (java.net.http.HttpTimeoutException expected) {
                timedOut = true;
            }
            check(timedOut, "slow request exceeds client deadline");
            check(slowFinished.await(5, TimeUnit.SECONDS), "server handler finishes after client timeout");
            HttpResponse<String> afterTimeout = client.send(request(port, "/health", Duration.ofSeconds(5)),
                    HttpResponse.BodyHandlers.ofString());
            check(afterTimeout.statusCode() == 200 && afterTimeout.body().equals("local-ok\n"),
                    "server remains usable after client timeout");
            System.out.println("LocalHttpServerTest: health, 404, client timeout and post-timeout health passed");
        } finally {
            server.stop(0);
        }
    }

    private static HttpRequest request(int port, String path, Duration timeout) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(timeout).GET().build();
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }
}
