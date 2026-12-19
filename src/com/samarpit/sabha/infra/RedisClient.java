package com.samarpit.sabha.infra;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Lightweight zero-dependency Redis RESP client for hot caching & distributed rate limiting.
 * Activates automatically when REDIS_HOST is set; gracefully no-ops when unset.
 */
public final class RedisClient {
    private static final int TIMEOUT_MS = 1200;

    private RedisClient() {
    }

    public static boolean isEnabled() {
        String host = System.getenv("REDIS_HOST");
        return host != null && !host.isBlank();
    }

    private static String host() {
        return System.getenv("REDIS_HOST").trim();
    }

    private static int port() {
        String p = System.getenv("REDIS_PORT");
        if (p == null || p.isBlank()) return 6379;
        try {
            return Integer.parseInt(p.trim());
        } catch (NumberFormatException e) {
            return 6379;
        }
    }

    public static boolean ping() {
        if (!isEnabled()) return false;
        String resp = sendCommand("PING");
        return resp != null && resp.contains("PONG");
    }

    public static String get(String key) {
        if (!isEnabled()) return null;
        return sendCommand("GET", key);
    }

    public static void setEx(String key, int ttlSeconds, String value) {
        if (!isEnabled()) return;
        sendCommand("SETEX", key, String.valueOf(ttlSeconds), value);
    }

    public static void del(String key) {
        if (!isEnabled()) return;
        sendCommand("DEL", key);
    }

    /**
     * Atomic distributed counter increment with TTL window (returns -1 on failure).
     */
    public static long incrWithTtl(String key, int windowSeconds) {
        if (!isEnabled()) return -1;
        String countStr = sendCommand("INCR", key);
        if (countStr == null) return -1;
        try {
            long count = Long.parseLong(countStr.trim());
            if (count == 1L) {
                sendCommand("EXPIRE", key, String.valueOf(windowSeconds));
            }
            return count;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static String sendCommand(String... args) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host(), port()), TIMEOUT_MS);
            socket.setSoTimeout(TIMEOUT_MS);

            OutputStream out = socket.getOutputStream();
            StringBuilder cmd = new StringBuilder();
            cmd.append('*').append(args.length).append("\r\n");
            for (String arg : args) {
                byte[] b = arg.getBytes(StandardCharsets.UTF_8);
                cmd.append('$').append(b.length).append("\r\n").append(arg).append("\r\n");
            }
            out.write(cmd.toString().getBytes(StandardCharsets.UTF_8));
            out.flush();

            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            String line = in.readLine();
            if (line == null || line.isEmpty()) return null;
            char prefix = line.charAt(0);
            if (prefix == '+' || prefix == ':') {
                return line.substring(1);
            }
            if (prefix == '$') {
                int len = Integer.parseInt(line.substring(1));
                if (len < 0) return null;
                char[] buf = new char[len];
                int read = 0;
                while (read < len) {
                    int n = in.read(buf, read, len - read);
                    if (n < 0) break;
                    read += n;
                }
                return new String(buf, 0, read);
            }
            return null;
        } catch (IOException | NumberFormatException ignored) {
            return null;
        }
    }
}
