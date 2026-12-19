package com.samarpit.sabha.model;

import com.samarpit.sabha.util.TimeUtil;
import java.io.Serializable;
import java.time.LocalDate;

public class Sabha implements Serializable {
    private static final long serialVersionUID = 1L;

    private long id;
    private LocalDate date;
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

    public String getDateIso() {
        return date != null ? date.toString() : "";
    }

    public String getFormattedDate() {
        return TimeUtil.formatSabhaDate(date);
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
}
