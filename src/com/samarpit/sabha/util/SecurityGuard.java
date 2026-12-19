package com.samarpit.sabha.util;

import com.samarpit.sabha.infra.EventBusClient;
import com.samarpit.sabha.infra.RedisClient;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Brute-force account lockout & structured SIEM-ready JSON security logger.
 * Locks an (email + IP) pair for 15 minutes after 5 consecutive failed logins.
 */
public final class SecurityGuard {
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int LOCKOUT_SECONDS = 900; // 15 minutes

    private static final ConcurrentHashMap<String, AttemptState> LOCAL_ATTEMPTS = new ConcurrentHashMap<>();

    private static final class AttemptState {
        int failures;
        long lockedUntilMs;
        long lastAttemptMs;
    }

    private SecurityGuard() {
    }

    public static long getLockoutMinutesRemaining(String email, String ip) {
        String key = buildKey(email, ip);
        if (RedisClient.isEnabled()) {
            String lockedVal = RedisClient.get("lock:" + key);
            if (lockedVal != null) {
                try {
                    long untilMs = Long.parseLong(lockedVal.trim());
                    long diffMs = untilMs - System.currentTimeMillis();
                    if (diffMs > 0) {
                        return Math.max(1, (diffMs + 59_999) / 60_000);
                    }
                } catch (NumberFormatException ignored) {
                }
            }
            return 0;
        }

        AttemptState st = LOCAL_ATTEMPTS.get(key);
        if (st == null) return 0;
        long diffMs = st.lockedUntilMs - System.currentTimeMillis();
        if (diffMs > 0) {
            return Math.max(1, (diffMs + 59_999) / 60_000);
        }
        return 0;
    }

    /**
     * Records a failed login attempt and returns true if lockout was just triggered.
     */
    public static boolean recordLoginFailure(String email, String ip) {
        String key = buildKey(email, ip);
        boolean lockedNow = false;

        if (RedisClient.isEnabled()) {
            long count = RedisClient.incrWithTtl("fail:" + key, LOCKOUT_SECONDS);
            if (count >= MAX_FAILED_ATTEMPTS) {
                long untilMs = System.currentTimeMillis() + (LOCKOUT_SECONDS * 1000L);
                RedisClient.setEx("lock:" + key, LOCKOUT_SECONDS, String.valueOf(untilMs));
                lockedNow = true;
            }
        } else {
            if (LOCAL_ATTEMPTS.size() > 5000) {
                LOCAL_ATTEMPTS.clear();
            }
            AttemptState st = LOCAL_ATTEMPTS.computeIfAbsent(key, k -> new AttemptState());
            synchronized (st) {
                long now = System.currentTimeMillis();
                if (now - st.lastAttemptMs > LOCKOUT_SECONDS * 1000L) {
                    st.failures = 0;
                    st.lockedUntilMs = 0;
                }
                st.lastAttemptMs = now;
                st.failures++;
                if (st.failures >= MAX_FAILED_ATTEMPTS) {
                    st.lockedUntilMs = now + (LOCKOUT_SECONDS * 1000L);
                    lockedNow = true;
                }
            }
        }

        logSecurityEvent(lockedNow ? "account_locked" : "login_failed", email, ip,
                lockedNow ? "Locked for 15 minutes after 5 failed attempts" : "Invalid credentials");
        return lockedNow;
    }

    public static void clearLoginFailures(String email, String ip) {
        String key = buildKey(email, ip);
        if (RedisClient.isEnabled()) {
            RedisClient.del("fail:" + key);
            RedisClient.del("lock:" + key);
        }
        LOCAL_ATTEMPTS.remove(key);
    }

    public static void logSecurityEvent(String eventType, String actor, String ip, String detail) {
        String line = "{\"siem\":\"samarpit-security\",\"ts\":" + q(Instant.now().toString())
                + ",\"event\":" + q(eventType)
                + ",\"actor\":" + q(actor != null ? actor : "anonymous")
                + ",\"ip\":" + q(ip != null ? ip : "unknown")
                + ",\"detail\":" + q(detail != null ? detail : "") + "}";
        System.out.println(line);
        EventBusClient.publishAsync("security." + eventType, actor != null ? actor : "anonymous",
                "[" + ip + "] " + detail);
    }

    private static String buildKey(String email, String ip) {
        String e = email == null ? "" : email.toLowerCase().trim();
        String i = ip == null ? "" : ip.trim();
        return e + "|" + i;
    }

    private static String q(String s) {
        if (s == null) return "\"\"";
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ") + "\"";
    }
}
