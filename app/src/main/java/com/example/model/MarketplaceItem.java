package com.example.model;

public class MarketplaceItem {
    public final long id;
    public final long sellerFarmerId;
    public final String sellerName;
    public final String sellerPhone;
    public final String title;
    public final String category;
    public final double priceInr;
    public final String unit;
    public final String state;
    public final String district;
    public final String description;
    public final long createdAt;
    public final String status;

    public MarketplaceItem(long id, long sellerFarmerId, String sellerName, String sellerPhone,
                           String title, String category, double priceInr, String unit,
                           String state, String district, String description,
                           long createdAt, String status) {
        this.id = id;
        this.sellerFarmerId = sellerFarmerId;
        this.sellerName = sellerName;
        this.sellerPhone = sellerPhone;
        this.title = title;
        this.category = category;
        this.priceInr = priceInr;
        this.unit = unit;
        this.state = state;
        this.district = district;
        this.description = description;
        this.createdAt = createdAt;
        this.status = status;
    }
}
