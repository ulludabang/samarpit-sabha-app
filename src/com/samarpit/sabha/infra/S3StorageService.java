package com.samarpit.sabha.infra;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Pure Java 17 S3-compatible object storage client (AWS SigV4) for MinIO / AWS S3.
 * Archives Sabha calendar invites (.ics) asynchronously when S3_ENDPOINT is configured.
 */
public final class S3StorageService {
    private static final DateTimeFormatter AMZ_DATE = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");
    private static final DateTimeFormatter DATE_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "sabha-s3-archiver");
        t.setDaemon(true);
        return t;
    });

    private S3StorageService() {
    }

    public static boolean isEnabled() {
        String ep = System.getenv("S3_ENDPOINT");
        return ep != null && !ep.isBlank();
    }

    private static String endpoint() {
        return System.getenv("S3_ENDPOINT").trim().replaceAll("/+$", "");
    }

    private static String bucket() {
        String b = System.getenv("S3_BUCKET");
        return (b != null && !b.isBlank()) ? b.trim() : "samarpit-media";
    }

    private static String accessKey() {
        String k = System.getenv("S3_ACCESS_KEY");
        return (k != null && !k.isBlank()) ? k.trim() : "minioadmin";
    }

    private static String secretKey() {
        String s = System.getenv("S3_SECRET_KEY");
        return (s != null && !s.isBlank()) ? s.trim() : "minioadmin123";
    }

    public static boolean ping() {
        if (!isEnabled()) return false;
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint() + "/minio/health/live"))
                    .timeout(Duration.ofSeconds(3))
                    .GET()
                    .build();
            HttpResponse<Void> resp = HTTP.send(req, HttpResponse.BodyHandlers.discarding());
            return resp.statusCode() >= 200 && resp.statusCode() < 300;
        } catch (Exception e) {
            return false;
        }
    }

    public static void uploadTextAsync(String objectKey, String contentType, String content) {
        if (!isEnabled() || objectKey == null || content == null) return;
        WORKER.submit(() -> {
            try {
                byte[] payload = content.getBytes(StandardCharsets.UTF_8);
                URI uri = URI.create(endpoint() + "/" + bucket() + "/" + objectKey.replaceAll("^/+", ""));
                String hostHeader = uri.getHost() + (uri.getPort() > 0 ? ":" + uri.getPort() : "");
                ZonedDateTime now = ZonedDateTime.now(ZoneOffset.UTC);
                String amzDate = now.format(AMZ_DATE);
                String dateStamp = now.format(DATE_STAMP);
                String region = "us-east-1";
                String payloadHash = sha256Hex(payload);

                String canonicalHeaders = "host:" + hostHeader + "\n"
                        + "x-amz-content-sha256:" + payloadHash + "\n"
                        + "x-amz-date:" + amzDate + "\n";
                String signedHeaders = "host;x-amz-content-sha256;x-amz-date";
                String canonicalReq = "PUT\n" + uri.getRawPath() + "\n\n"
                        + canonicalHeaders + "\n" + signedHeaders + "\n" + payloadHash;

                String credentialScope = dateStamp + "/" + region + "/s3/aws4_request";
                String stringToSign = "AWS4-HMAC-SHA256\n" + amzDate + "\n"
                        + credentialScope + "\n" + sha256Hex(canonicalReq.getBytes(StandardCharsets.UTF_8));

                byte[] signingKey = getSignatureKey(secretKey(), dateStamp, region, "s3");
                String signature = bytesToHex(hmacSha256(signingKey, stringToSign));

                String auth = "AWS4-HMAC-SHA256 Credential=" + accessKey() + "/" + credentialScope
                        + ", SignedHeaders=" + signedHeaders + ", Signature=" + signature;

                HttpRequest req = HttpRequest.newBuilder()
                        .uri(uri)
                        .timeout(Duration.ofSeconds(5))
                        .header("Content-Type", contentType)
                        .header("x-amz-content-sha256", payloadHash)
                        .header("x-amz-date", amzDate)
                        .header("Authorization", auth)
                        .PUT(HttpRequest.BodyPublishers.ofByteArray(payload))
                        .build();
                HTTP.send(req, HttpResponse.BodyHandlers.discarding());
            } catch (Exception ignored) {
            }
        });
    }

    public static void shutdown() {
        WORKER.shutdownNow();
    }

    private static byte[] getSignatureKey(String key, String dateStamp, String region, String service) throws Exception {
        byte[] kDate = hmacSha256(("AWS4" + key).getBytes(StandardCharsets.UTF_8), dateStamp);
        byte[] kRegion = hmacSha256(kDate, region);
        byte[] kService = hmacSha256(kRegion, service);
        return hmacSha256(kService, "aws4_request");
    }

    private static byte[] hmacSha256(byte[] key, String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
    }

    private static String sha256Hex(byte[] data) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        return bytesToHex(md.digest(data));
    }

    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
