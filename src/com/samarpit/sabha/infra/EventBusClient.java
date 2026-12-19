package com.samarpit.sabha.infra;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Asynchronous event publisher to RabbitMQ (via RabbitMQ HTTP Management API).
 * Decouples background events & spikes from HTTP response latency; no-ops if RABBITMQ_API_URL is unset.
 */
public final class EventBusClient {
    private static final String QUEUE_NAME = "sabha.events";
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "sabha-event-bus");
        t.setDaemon(true);
        return t;
    });
    private static volatile boolean queueDeclared = false;

    private EventBusClient() {
    }

    public static boolean isEnabled() {
        String url = System.getenv("RABBITMQ_API_URL");
        return url != null && !url.isBlank();
    }

    private static String baseUrl() {
        return System.getenv("RABBITMQ_API_URL").trim().replaceAll("/+$", "");
    }

    private static String authHeader() {
        String user = System.getenv("RABBITMQ_USER");
        String pass = System.getenv("RABBITMQ_PASS");
        if (user == null || user.isBlank()) user = "guest";
        if (pass == null || pass.isBlank()) pass = "guest";
        return "Basic " + Base64.getEncoder().encodeToString((user + ":" + pass).getBytes(StandardCharsets.UTF_8));
    }

    public static boolean ping() {
        if (!isEnabled()) return false;
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl() + "/api/overview"))
                    .timeout(Duration.ofSeconds(3))
                    .header("Authorization", authHeader())
                    .GET()
                    .build();
            HttpResponse<Void> resp = HTTP.send(req, HttpResponse.BodyHandlers.discarding());
            return resp.statusCode() >= 200 && resp.statusCode() < 300;
        } catch (Exception e) {
            return false;
        }
    }

    public static void publishAsync(String eventType, String actorEmail, String summary) {
        if (!isEnabled()) return;
        WORKER.submit(() -> {
            try {
                ensureQueue();
                String eventJson = "{\"event\":" + q(eventType)
                        + ",\"actor\":" + q(actorEmail)
                        + ",\"summary\":" + q(summary)
                        + ",\"timestamp\":" + q(Instant.now().toString()) + "}";
                String envelope = "{\"properties\":{\"content_type\":\"application/json\",\"delivery_mode\":2},"
                        + "\"routing_key\":" + q(QUEUE_NAME) + ","
                        + "\"payload\":" + q(eventJson) + ","
                        + "\"payload_encoding\":\"string\"}";

                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl() + "/api/exchanges/%2F/amq.default/publish"))
                        .timeout(Duration.ofSeconds(4))
                        .header("Authorization", authHeader())
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(envelope))
                        .build();
                HTTP.send(req, HttpResponse.BodyHandlers.discarding());
            } catch (Exception ignored) {
            }
        });
    }

    private static void ensureQueue() throws Exception {
        if (queueDeclared) return;
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl() + "/api/queues/%2F/" + QUEUE_NAME))
                .timeout(Duration.ofSeconds(3))
                .header("Authorization", authHeader())
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString("{\"durable\":true}"))
                .build();
        HttpResponse<Void> resp = HTTP.send(req, HttpResponse.BodyHandlers.discarding());
        if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
            queueDeclared = true;
        }
    }

    public static void shutdown() {
        WORKER.shutdownNow();
    }

    private static String q(String s) {
        if (s == null) return "\"\"";
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
    }
}
