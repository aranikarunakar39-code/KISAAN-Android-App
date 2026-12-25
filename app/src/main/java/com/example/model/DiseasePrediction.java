package com.example.model;

public class DiseasePrediction {
    public final String rawLabel;
    public final String cropName;
    public final String conditionName;
    public final float confidence;
    public final boolean isHealthy;

    public DiseasePrediction(String rawLabel, String cropName, String conditionName,
                             float confidence, boolean isHealthy) {
        this.rawLabel = rawLabel;
        this.cropName = cropName;
        this.conditionName = conditionName;
        this.confidence = confidence;
        this.isHealthy = isHealthy;
    }
}
