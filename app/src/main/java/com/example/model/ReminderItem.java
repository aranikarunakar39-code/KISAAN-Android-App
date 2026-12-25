package com.example.model;

public class ReminderItem {
    public final long id;
    public final long farmerId;
    public final String title;
    public final String category;
    public final long dueTimestamp;
    public final boolean completed;
    public final String notes;

    public ReminderItem(long id, long farmerId, String title, String category,
                        long dueTimestamp, boolean completed, String notes) {
        this.id = id;
        this.farmerId = farmerId;
        this.title = title;
        this.category = category;
        this.dueTimestamp = dueTimestamp;
        this.completed = completed;
        this.notes = notes;
    }
}
