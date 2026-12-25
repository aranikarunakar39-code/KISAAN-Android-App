package com.example.model;

public class ChatMessage {
    public final boolean fromUser;
    public final String text;
    public final long timestamp;
    public final boolean isSampleNotice;

    public ChatMessage(boolean fromUser, String text, long timestamp, boolean isSampleNotice) {
        this.fromUser = fromUser;
        this.text = text;
        this.timestamp = timestamp;
        this.isSampleNotice = isSampleNotice;
    }
}
