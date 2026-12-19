package com.samarpit.sabha.infra;

import com.samarpit.sabha.model.Child;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Elasticsearch REST client for typo-tolerant full-text search across Bhulku records.
 * Activates automatically when ELASTICSEARCH_URL is set; gracefully falls back to MySQL when unset.
 */
public final class SearchIndexClient {
    private static final String INDEX = "samarpit_bhulku";
    private static final Pattern ID_PATTERN = Pattern.compile("\"_id\"\\s*:\\s*\"(\\d+)\"");
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "sabha-es-indexer");
        t.setDaemon(true);
        return t;
    });

    private SearchIndexClient() {
    }

    public static boolean isEnabled() {
        String url = System.getenv("ELASTICSEARCH_URL");
        return url != null && !url.isBlank();
    }

    private static String baseUrl() {
        return System.getenv("ELASTICSEARCH_URL").trim().replaceAll("/+$", "");
    }

    public static boolean ping() {
        if (!isEnabled()) return false;
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl() + "/_cluster/health"))
                    .timeout(Duration.ofSeconds(3))
                    .GET()
                    .build();
            HttpResponse<Void> resp = HTTP.send(req, HttpResponse.BodyHandlers.discarding());
            return resp.statusCode() >= 200 && resp.statusCode() < 300;
        } catch (Exception e) {
            return false;
        }
    }

    public static void indexChildAsync(Child c) {
        if (!isEnabled() || c == null || c.getId() <= 0) return;
        WORKER.submit(() -> {
            try {
                String doc = "{"
                        + "\"id\":" + c.getId() + ","
                        + "\"name\":" + q(c.getName()) + ","
                        + "\"cls\":" + q(c.getCls()) + ","
                        + "\"phone\":" + q(c.getPhone()) + ","
                        + "\"hobby\":" + q(c.getHobby()) + ","
                        + "\"food\":" + q(c.getFood()) + ","
                        + "\"address\":" + q(c.getAddress())
                        + "}";
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl() + "/" + INDEX + "/_doc/" + c.getId() + "?refresh=true"))
                        .timeout(Duration.ofSeconds(4))
                        .header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString(doc))
                        .build();
                HTTP.send(req, HttpResponse.BodyHandlers.discarding());
            } catch (Exception ignored) {
            }
        });
    }

    public static void deleteChildAsync(long childId) {
        if (!isEnabled() || childId <= 0) return;
        WORKER.submit(() -> {
            try {
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl() + "/" + INDEX + "/_doc/" + childId + "?refresh=true"))
                        .timeout(Duration.ofSeconds(4))
                        .DELETE()
                        .build();
                HTTP.send(req, HttpResponse.BodyHandlers.discarding());
            } catch (Exception ignored) {
            }
        });
    }

    /**
     * Fuzzy multi-field search returning matching Bhulku IDs, or null if ES is disabled/unavailable.
     */
    public static List<Long> searchChildIds(String query) {
        if (!isEnabled() || query == null || query.isBlank()) return null;
        try {
            String body = "{\"size\":200,\"_source\":false,\"query\":{\"multi_match\":{"
                    + "\"query\":" + q(query.trim()) + ","
                    + "\"fields\":[\"name^3\",\"cls^2\",\"phone^2\",\"hobby\",\"food\",\"address\"],"
                    + "\"fuzziness\":\"AUTO\"}}}";
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl() + "/" + INDEX + "/_search"))
                    .timeout(Duration.ofSeconds(3))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                return null;
            }
            List<Long> ids = new ArrayList<>();
            Matcher m = ID_PATTERN.matcher(resp.body());
            while (m.find()) {
                ids.add(Long.parseLong(m.group(1)));
            }
            return ids;
        } catch (Exception e) {
            return null;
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
