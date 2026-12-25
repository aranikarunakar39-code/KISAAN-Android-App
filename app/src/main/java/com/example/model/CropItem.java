package com.example.model;

public class CropItem {
    public final long id;
    public final long farmerId;
    public final String name;
    public final String variety;
    public final double areaAcres;
    public final String stage;
    public final String plantedDate;
    public final String notes;
    public final long createdAt;

    public CropItem(long id, long farmerId, String name, String variety,
                    double areaAcres, String stage, String plantedDate,
                    String notes, long createdAt) {
        this.id = id;
        this.farmerId = farmerId;
        this.name = name;
        this.variety = variety;
        this.areaAcres = areaAcres;
        this.stage = stage;
        this.plantedDate = plantedDate;
        this.notes = notes;
        this.createdAt = createdAt;
    }
}
