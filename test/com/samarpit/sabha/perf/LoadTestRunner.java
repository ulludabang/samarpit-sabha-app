package com.samarpit.sabha.perf;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Concurrent Load & Spike Performance Benchmark for SAMARPIT IRANIWADI.
 * Runs 20 concurrent virtual users across /health, /login, and /assets/css/styles.css,
 * computing p50 / p90 / p95 / p99 latency, throughput (req/s), and error rate.
 */
public final class LoadTestRunner {

    public static void main(String[] args) throws Exception {
        String baseUrl = System.getProperty("test.baseUrl", "http://localhost:8080/samarpit-sabha").replaceAll("/+$", "");
        int virtualUsers = Integer.getInteger("load.users", 20);
        int requestsPerUser = Integer.getInteger("load.requests", 10);
        int totalRequests = virtualUsers * requestsPerUser;

        String[] endpoints = {"/health", "/login", "/assets/css/styles.css"};

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        // Warmup request
        client.send(HttpRequest.newBuilder(URI.create(baseUrl + "/health")).GET().build(),
                HttpResponse.BodyHandlers.discarding());

        List<Long> latenciesMs = Collections.synchronizedList(new ArrayList<>(totalRequests));
        AtomicInteger success2xx = new AtomicInteger(0);
        AtomicInteger failures = new AtomicInteger(0);

        ExecutorService pool = Executors.newFixedThreadPool(virtualUsers);
        List<Callable<Void>> tasks = new ArrayList<>(virtualUsers);

        long suiteStart = System.nanoTime();
        for (int u = 0; u < virtualUsers; u++) {
            final int userIdx = u;
            tasks.add(() -> {
                for (int r = 0; r < requestsPerUser; r++) {
                    String path = endpoints[(userIdx + r) % endpoints.length];
                    long t0 = System.nanoTime();
                    try {
                        HttpRequest req = HttpRequest.newBuilder()
                                .uri(URI.create(baseUrl + path))
                                .timeout(Duration.ofSeconds(15))
                                .GET()
                                .build();
                        HttpResponse<Void> resp = client.send(req, HttpResponse.BodyHandlers.discarding());
                        long ms = (System.nanoTime() - t0) / 1_000_000L;
                        latenciesMs.add(ms);
                        if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                            success2xx.incrementAndGet();
                        } else {
                            failures.incrementAndGet();
                        }
                    } catch (Exception e) {
                        long ms = (System.nanoTime() - t0) / 1_000_000L;
                        latenciesMs.add(ms);
                        failures.incrementAndGet();
                    }
                }
                return null;
            });
        }

        List<Future<Void>> futures = pool.invokeAll(tasks);
        for (Future<Void> f : futures) {
            f.get();
        }
        pool.shutdown();

        double totalSec = (System.nanoTime() - suiteStart) / 1_000_000_000.0;
        Collections.sort(latenciesMs);

        long min = latenciesMs.get(0);
        long p50 = percentile(latenciesMs, 50);
        long p90 = percentile(latenciesMs, 90);
        long p95 = percentile(latenciesMs, 95);
        long p99 = percentile(latenciesMs, 99);
        long max = latenciesMs.get(latenciesMs.size() - 1);
        double rps = totalRequests / Math.max(0.001, totalSec);
        double errPct = (failures.get() * 100.0) / totalRequests;

        System.out.println("============================================================");
        System.out.println("SAMARPIT IRANIWADI — Load & Latency Benchmark Report");
        System.out.println("Target URL      : " + baseUrl);
        System.out.println("Concurrency     : " + virtualUsers + " virtual users x " + requestsPerUser + " requests = " + totalRequests + " total");
        System.out.printf("Duration        : %.2f s (Throughput: %.1f req/s)%n", totalSec, rps);
        System.out.printf("Success / Error : %d OK / %d Failed (%.2f%% error rate)%n", success2xx.get(), failures.get(), errPct);
        System.out.printf("Latency (ms)    : min=%d  p50=%d  p90=%d  p95=%d  p99=%d  max=%d%n", min, p50, p90, p95, p99, max);
        System.out.println("============================================================");

        if (failures.get() > 0) {
            throw new IllegalStateException("Load test failed: " + failures.get() + " requests did not return 2xx");
        }
    }

    private static long percentile(List<Long> sorted, int pct) {
        int idx = (int) Math.ceil((pct / 100.0) * sorted.size()) - 1;
        return sorted.get(Math.max(0, Math.min(idx, sorted.size() - 1)));
    }
}
