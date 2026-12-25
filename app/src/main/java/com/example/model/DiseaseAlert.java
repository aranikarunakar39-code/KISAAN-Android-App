package com.example.model;

public class DiseaseAlert {
    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_SUSPECTED = "SUSPECTED";
    public static final String STATUS_VERIFIED = "VERIFIED";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_RESOLVED = "RESOLVED";

    public final long id;
    public final String firestoreId;
    public final String reporterUid;
    public final String state;
    public final String district;
    public final String cropName;
    public final String diseaseName;
    public final String severity;
    public final String affectedArea;
    public final String description;
    public final Double latitude;
    public final Double longitude;
    public final String photoPath;
    public final String photoThumbnailBase64;
    public final String symptoms;
    public final String preventiveMeasures;
    public final long reportedAt;
    public final String reportedByPhone;
    public final String status;
    public final String verifiedBy;
    public final long verifiedAt;
    public final String adminNote;
    public final boolean syncedToCloud;

    /** Backward-compatible constructor for existing callers and tests. */
    public DiseaseAlert(long id, String state, String district, String cropName,
                        String diseaseName, String severity, String description,
                        long reportedAt, String reportedByPhone, String status) {
        this(id, "", "", state, district, cropName, diseaseName, severity, "",
                description, null, null, "", "", "", "", reportedAt,
                reportedByPhone, status, "", 0L, "", false);
    }

    public DiseaseAlert(long id, String firestoreId, String reporterUid, String state,
                        String district, String cropName, String diseaseName, String severity,
                        String affectedArea, String description, Double latitude, Double longitude,
                        String photoPath, String photoThumbnailBase64, String symptoms,
                        String preventiveMeasures, long reportedAt, String reportedByPhone,
                        String status, String verifiedBy, long verifiedAt, String adminNote,
                        boolean syncedToCloud) {
        this.id = id;
        this.firestoreId = firestoreId != null ? firestoreId : "";
        this.reporterUid = reporterUid != null ? reporterUid : "";
        this.state = state != null ? state : "";
        this.district = district != null ? district : "";
        this.cropName = cropName != null ? cropName : "";
        this.diseaseName = diseaseName != null ? diseaseName : "";
        this.severity = severity != null ? severity : "MODERATE";
        this.affectedArea = affectedArea != null ? affectedArea : "";
        this.description = description != null ? description : "";
        this.latitude = latitude;
        this.longitude = longitude;
        this.photoPath = photoPath != null ? photoPath : "";
        this.photoThumbnailBase64 = photoThumbnailBase64 != null ? photoThumbnailBase64 : "";
        this.symptoms = symptoms != null ? symptoms : "";
        this.preventiveMeasures = preventiveMeasures != null ? preventiveMeasures : "";
        this.reportedAt = reportedAt;
        this.reportedByPhone = reportedByPhone != null ? reportedByPhone : "";
        this.status = status != null ? status : STATUS_PENDING;
        this.verifiedBy = verifiedBy != null ? verifiedBy : "";
        this.verifiedAt = verifiedAt;
        this.adminNote = adminNote != null ? adminNote : "";
        this.syncedToCloud = syncedToCloud;
    }

    public boolean isVerified() {
        return STATUS_VERIFIED.equalsIgnoreCase(status) || "ACTIVE".equalsIgnoreCase(status);
    }

    public boolean isResolved() {
        return STATUS_RESOLVED.equalsIgnoreCase(status);
    }

    public boolean isRejected() {
        return STATUS_REJECTED.equalsIgnoreCase(status);
    }

    public boolean isPendingOrSuspected() {
        return STATUS_PENDING.equalsIgnoreCase(status) || STATUS_SUSPECTED.equalsIgnoreCase(status);
    }

    public boolean hasCoordinates() {
        return latitude != null && longitude != null
                && !Double.isNaN(latitude) && !Double.isNaN(longitude)
                && latitude >= -90.0 && latitude <= 90.0
                && longitude >= -180.0 && longitude <= 180.0;
    }

    public boolean hasPhoto() {
        return (photoPath != null && !photoPath.trim().isEmpty())
                || (photoThumbnailBase64 != null && !photoThumbnailBase64.trim().isEmpty());
    }
}
