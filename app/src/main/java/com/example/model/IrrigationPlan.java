package com.example.model;

public class IrrigationPlan {
    public final long id;
    public final long farmerId;
    public final String cropName;
    public final String soilType;
    public final double areaAcres;
    public final double waterLitersPerCycle;
    public final int intervalDays;
    public final String recommendedMethod;
    public final long createdAt;

    public IrrigationPlan(long id, long farmerId, String cropName, String soilType,
                          double areaAcres, double waterLitersPerCycle, int intervalDays,
                          String recommendedMethod, long createdAt) {
        this.id = id;
        this.farmerId = farmerId;
        this.cropName = cropName;
        this.soilType = soilType;
        this.areaAcres = areaAcres;
        this.waterLitersPerCycle = waterLitersPerCycle;
        this.intervalDays = intervalDays;
        this.recommendedMethod = recommendedMethod;
        this.createdAt = createdAt;
    }
}
