package com.example.model;

public class Farmer {
    public final long id;
    public final String fullName;
    public final String phone;
    public final String state;
    public final String district;
    public final String languageCode;
    public final long createdAt;

    public Farmer(long id, String fullName, String phone, String state,
                  String district, String languageCode, long createdAt) {
        this.id = id;
        this.fullName = fullName;
        this.phone = phone;
        this.state = state;
        this.district = district;
        this.languageCode = languageCode;
        this.createdAt = createdAt;
    }
}
