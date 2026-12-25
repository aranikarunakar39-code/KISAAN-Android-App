package com.example.model;

public class DiseaseScan {
    public final long id;
    public final long farmerId;
    public final String predictedLabel;
    public final String cropName;
    public final String conditionName;
    public final float confidence;
    public final String topPredictions;
    public final String advice;
    public final String imagePath;
    public final long scannedAt;

    public DiseaseScan(long id, long farmerId, String predictedLabel, String cropName,
                       String conditionName, float confidence, String topPredictions,
                       String advice, String imagePath, long scannedAt) {
        this.id = id;
        this.farmerId = farmerId;
        this.predictedLabel = predictedLabel;
        this.cropName = cropName;
        this.conditionName = conditionName;
        this.confidence = confidence;
        this.topPredictions = topPredictions;
        this.advice = advice;
        this.imagePath = imagePath;
        this.scannedAt = scannedAt;
    }
}
