package org.example.dev;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import org.example.data.PersonCatalog;

/**
 * Development-only HTTP server for {@code requests.http} and the HTTP demo.
 * It serves the same catalog that the random source uses.
 */
public final class MockHttpServer {

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        byte[] people = new PersonCatalog(new ObjectMapper()).json().getBytes(StandardCharsets.UTF_8);

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/people.json", exchange -> respond(
                exchange, 200, people, "application/json; charset=utf-8"));
        server.createContext("/health", exchange -> respond(
                exchange, 200, "ok".getBytes(StandardCharsets.UTF_8), "text/plain; charset=utf-8"));
        server.createContext("/", exchange -> respond(
                exchange, 404, "Not found".getBytes(StandardCharsets.UTF_8),
                "text/plain; charset=utf-8"));
        server.start();

        System.out.println("Mock HTTP server: http://127.0.0.1:" + port + "/people.json");
        System.out.println("Press Ctrl+C to stop.");
    }

    private static void respond(HttpExchange exchange, int status, byte[] body, String contentType)
            throws IOException {
        exchange.getResponseHeaders().add("Content-Type", contentType);
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }
}
