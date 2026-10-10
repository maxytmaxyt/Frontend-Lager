package de.smartlager.app.model;

public class HistoryEntry {
    public String timestamp;
    public String action;
    public String details;

    public HistoryEntry(String timestamp, String action, String details) {
        this.timestamp = timestamp;
        this.action = action;
        this.details = details;
    }
}
