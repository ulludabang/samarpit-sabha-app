package com.samarpit.sabha.model;

import com.samarpit.sabha.util.TimeUtil;
import java.io.Serializable;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class Sabha implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter TIME_12H = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter TIME_24H = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter GCAL_DT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss");

    private long id;
    private LocalDate date;
    private LocalTime time;
    private String topic;
    private String host;
    private String recap;
    private boolean ended;

    // Aggregated attendance counts
    private int markedCount;
    private int presentCount;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }

    public LocalTime getTime() { return time; }
    public void setTime(LocalTime time) { this.time = time; }

    public String getDateIso() {
        return date != null ? date.toString() : "";
    }

    public String getTimeIso() {
        return time != null ? time.format(TIME_24H) : "";
    }

    public String getFormattedDate() {
        return TimeUtil.formatSabhaDate(date);
    }

    public String getFormattedTime() {
        return time != null ? time.format(TIME_12H) : "";
    }

    public LocalTime getEffectiveStartTime() {
        return time != null ? time : LocalTime.of(17, 0);
    }

    public String getTopic() { return topic; }
    public void setTopic(String topic) { this.topic = topic; }

    public String getHost() { return host; }
    public void setHost(String host) { this.host = host; }

    public String getRecap() { return recap; }
    public void setRecap(String recap) { this.recap = recap; }

    public boolean isEnded() { return ended; }
    public void setEnded(boolean ended) { this.ended = ended; }

    public int getMarkedCount() { return markedCount; }
    public void setMarkedCount(int markedCount) { this.markedCount = markedCount; }

    public int getPresentCount() { return presentCount; }
    public void setPresentCount(int presentCount) { this.presentCount = presentCount; }

    public boolean isPast() {
        return ended || (date != null && date.isBefore(LocalDate.now()));
    }

    public boolean isToday() {
        return date != null && date.isEqual(LocalDate.now());
    }

    /**
     * Pre-filled Google Calendar quick-add link (works for all users with zero API setup).
     */
    public String getGoogleCalendarUrl() {
        if (date == null) {
            return "https://calendar.google.com";
        }
        LocalDateTime start = LocalDateTime.of(date, getEffectiveStartTime());
        LocalDateTime end = start.plusMinutes(90);
        String title = "SAMARPIT IRANIWADI Sabha: " + (topic != null ? topic : "Weekly Sabha");
        StringBuilder details = new StringBuilder();
        details.append("Vakta: ").append(host != null && !host.isBlank() ? host : "Not assigned");
        if (recap != null && !recap.isBlank()) {
            details.append("\n\nDetails:\n").append(recap);
        }
        return "https://calendar.google.com/calendar/render?action=TEMPLATE"
                + "&text=" + enc(title)
                + "&dates=" + start.format(GCAL_DT) + "/" + end.format(GCAL_DT)
                + "&ctz=Asia/Kolkata"
                + "&location=" + enc("Samarpit Iraniwadi")
                + "&details=" + enc(details.toString());
    }

    private String enc(String val) {
        return URLEncoder.encode(val == null ? "" : val, StandardCharsets.UTF_8);
    }
}
