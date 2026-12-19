package com.samarpit.sabha.util;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class TimeUtil {
    private static final DateTimeFormatter SABHA_DATE_FMT =
            DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter LOG_FALLBACK_FMT =
            DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.ENGLISH);

    private TimeUtil() {
    }

    public static String formatSabhaDate(LocalDate date) {
        if (date == null) {
            return "";
        }
        return date.format(SABHA_DATE_FMT);
    }

    public static String timeAgo(Timestamp ts) {
        if (ts == null) {
            return "";
        }
        Instant created = ts.toInstant();
        Instant now = Instant.now();
        long diffSec = Math.max(0, Duration.between(created, now).getSeconds());
        if (diffSec < 60) {
            return "Just now";
        }
        long diffMin = diffSec / 60;
        if (diffMin < 60) {
            return diffMin + "m ago";
        }
        long diffHour = diffMin / 60;
        if (diffHour < 24) {
            return diffHour + "h ago";
        }
        long diffDay = diffHour / 24;
        if (diffDay < 7) {
            return diffDay + "d ago";
        }
        return LOG_FALLBACK_FMT.format(created.atZone(ZoneId.systemDefault()));
    }
}
