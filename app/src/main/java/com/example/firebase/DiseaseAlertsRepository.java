package com.example.firebase;

import android.content.Context;
import android.util.Log;

import com.example.R;
import com.example.model.DiseaseAlert;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Cloud Firestore repository for Nearby Disease Alerts & Farmer Reports.
 * - Uses the provisioned named Firestore database (never default).
 * - Never writes phone numbers, emails, or names (PII) into public/shared documents.
 * - Farmers can only create PENDING reports and read their own reports.
 * - Only server-provisioned admins (/admins/{uid}) can verify reports into /diseaseAlerts.
 * - Never uses anonymous authentication or fake/seeded alerts.
 */
public class DiseaseAlertsRepository {
    private static final String TAG = "DiseaseAlertsRepo";
    public static final String COL_ALERTS = "diseaseAlerts";
    public static final String COL_REPORTS = "diseaseReports";
    public static final String COL_ADMINS = "admins";
    private static final int MAX_THUMB_B64_LEN = 95_000;

    public interface ListCallback {
        void onSuccess(List<DiseaseAlert> items);
        void onError(String message);
    }

    public interface ActionCallback {
        void onSuccess(String documentId);
        void onError(String message);
    }

    public interface AdminCheckCallback {
        void onResult(boolean isCloudAdmin);
    }

    private final Context appContext;
    private FirebaseFirestore db;

    public DiseaseAlertsRepository(Context context) {
        this.appContext = context.getApplicationContext();
    }

    private FirebaseFirestore getDb() {
        if (db != null) return db;
        try {
            if (com.google.firebase.FirebaseApp.getApps(appContext).isEmpty()) {
                return null;
            }
            String dbId = appContext.getString(R.string.firestore_database_id);
            db = FirebaseFirestore.getInstance(dbId);
            return db;
        } catch (IllegalStateException e) {
            Log.w(TAG, "FirebaseApp not initialized yet; cloud alerts disabled until initialized.");
            return null;
        }
    }

    public boolean isSignedIn() {
        return getCurrentUid() != null;
    }

    public String getCurrentUid() {
        try {
            if (com.google.firebase.FirebaseApp.getApps(appContext).isEmpty()) {
                return null;
            }
            FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
            return (u != null && !u.getUid().trim().isEmpty()) ? u.getUid() : null;
        } catch (IllegalStateException e) {
            return null;
        }
    }

    public void checkIsCloudAdmin(AdminCheckCallback callback) {
        String uid = getCurrentUid();
        FirebaseFirestore firestore = getDb();
        if (uid == null || firestore == null) {
            callback.onResult(false);
            return;
        }
        firestore.collection(COL_ADMINS).document(uid).get()
                .addOnSuccessListener(snap -> callback.onResult(
                        snap != null && snap.exists() && Boolean.TRUE.equals(snap.getBoolean("active"))))
                .addOnFailureListener(e -> callback.onResult(false));
    }

    /** Builds a rules-compliant report payload map with zero PII. */
    public static Map<String, Object> buildReportPayload(String reporterUid,
                                                         String state,
                                                         String district,
                                                         String cropName,
                                                         String diseaseName,
                                                         String severity,
                                                         String affectedArea,
                                                         String description,
                                                         Double latitude,
                                                         Double longitude,
                                                         String photoThumbnailBase64) {
        Map<String, Object> data = new HashMap<>();
        data.put("reporterUid", reporterUid);
        data.put("state", clamp(state, 80));
        data.put("district", clamp(district, 80));
        data.put("cropName", clamp(cropName, 100));
        data.put("diseaseName", clamp(diseaseName, 120));
        data.put("severity", normalizeSeverity(severity));
        putIfNonEmpty(data, "affectedArea", clamp(affectedArea, 120));
        putIfNonEmpty(data, "description", clamp(description, 1000));
        if (latitude != null && longitude != null
                && !Double.isNaN(latitude) && !Double.isNaN(longitude)
                && latitude >= -90.0 && latitude <= 90.0
                && longitude >= -180.0 && longitude <= 180.0) {
            data.put("latitude", latitude);
            data.put("longitude", longitude);
        }
        if (photoThumbnailBase64 != null && !photoThumbnailBase64.trim().isEmpty()
                && photoThumbnailBase64.length() <= MAX_THUMB_B64_LEN) {
            data.put("photoThumbnailBase64", photoThumbnailBase64);
        }
        data.put("status", DiseaseAlert.STATUS_PENDING);
        data.put("createdAt", FieldValue.serverTimestamp());
        data.put("updatedAt", FieldValue.serverTimestamp());
        return data;
    }

    public void submitPendingReport(String state,
                                    String district,
                                    String cropName,
                                    String diseaseName,
                                    String severity,
                                    String affectedArea,
                                    String description,
                                    Double latitude,
                                    Double longitude,
                                    String photoThumbnailBase64,
                                    ActionCallback callback) {
        String uid = getCurrentUid();
        FirebaseFirestore firestore = getDb();
        if (uid == null || firestore == null) {
            callback.onError("Google Sign-In required to upload to Firestore.");
            return;
        }
        String reportId = "rep_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
        Map<String, Object> data = buildReportPayload(uid, state, district, cropName, diseaseName,
                severity, affectedArea, description, latitude, longitude, photoThumbnailBase64);
        firestore.collection(COL_REPORTS).document(reportId).set(data)
                .addOnSuccessListener(v -> callback.onSuccess(reportId))
                .addOnFailureListener(e -> {
                    logError("CREATE", COL_REPORTS + "/" + reportId, e);
                    callback.onError(safeErr(e));
                });
    }

    public void fetchVerifiedAlerts(String stateFilter, String districtFilter, ListCallback callback) {
        FirebaseFirestore firestore = getDb();
        if (!isSignedIn() || firestore == null) {
            callback.onError("Sign in with Google to sync verified alerts.");
            return;
        }
        Query query = firestore.collection(COL_ALERTS);
        if (stateFilter != null && !stateFilter.trim().isEmpty()) {
            query = query.whereEqualTo("state", stateFilter.trim());
            if (districtFilter != null && !districtFilter.trim().isEmpty()) {
                query = query.whereEqualTo("district", districtFilter.trim());
            }
        }
        query.get()
                .addOnSuccessListener(snap -> callback.onSuccess(parseSnapshot(snap, true)))
                .addOnFailureListener(e -> {
                    logError("LIST", COL_ALERTS, e);
                    callback.onError(safeErr(e));
                });
    }

    public void fetchReports(boolean asCloudAdmin, ListCallback callback) {
        String uid = getCurrentUid();
        FirebaseFirestore firestore = getDb();
        if (uid == null || firestore == null) {
            callback.onError("Sign in with Google to view cloud submissions.");
            return;
        }
        Query query = asCloudAdmin
                ? firestore.collection(COL_REPORTS)
                : firestore.collection(COL_REPORTS).whereEqualTo("reporterUid", uid);
        query.get()
                .addOnSuccessListener(snap -> callback.onSuccess(parseSnapshot(snap, false)))
                .addOnFailureListener(e -> {
                    logError("LIST", COL_REPORTS, e);
                    callback.onError(safeErr(e));
                });
    }

    public void verifyAndPublishReport(DiseaseAlert report,
                                       String severity,
                                       String symptoms,
                                       String preventiveMeasures,
                                       String adminNote,
                                       ActionCallback callback) {
        String adminUid = getCurrentUid();
        FirebaseFirestore firestore = getDb();
        if (adminUid == null || firestore == null) {
            callback.onError("Google Sign-In required for admin cloud verification.");
            return;
        }
        if (report == null || report.firestoreId.trim().isEmpty()) {
            callback.onError("Report is not yet uploaded to Firestore.");
            return;
        }
        String alertId = "alert_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
        DocumentReference reportRef = firestore.collection(COL_REPORTS).document(report.firestoreId);
        DocumentReference alertRef = firestore.collection(COL_ALERTS).document(alertId);

        Map<String, Object> alertData = new HashMap<>();
        alertData.put("sourceReportId", report.firestoreId);
        alertData.put("state", clamp(report.state, 80));
        alertData.put("district", clamp(report.district, 80));
        alertData.put("cropName", clamp(report.cropName, 100));
        alertData.put("diseaseName", clamp(report.diseaseName, 120));
        alertData.put("severity", normalizeSeverity(severity));
        putIfNonEmpty(alertData, "affectedArea", clamp(report.affectedArea, 120));
        putIfNonEmpty(alertData, "description", clamp(report.description, 1000));
        putIfNonEmpty(alertData, "symptoms", clamp(symptoms, 1000));
        putIfNonEmpty(alertData, "preventiveMeasures", clamp(preventiveMeasures, 1000));
        if (report.hasCoordinates()) {
            alertData.put("latitude", report.latitude);
            alertData.put("longitude", report.longitude);
        }
        if (report.photoThumbnailBase64 != null && !report.photoThumbnailBase64.isEmpty()
                && report.photoThumbnailBase64.length() <= MAX_THUMB_B64_LEN) {
            alertData.put("photoThumbnailBase64", report.photoThumbnailBase64);
        }
        alertData.put("status", DiseaseAlert.STATUS_VERIFIED);
        alertData.put("verifiedByUid", adminUid);
        alertData.put("verifiedAt", FieldValue.serverTimestamp());
        alertData.put("createdAt", FieldValue.serverTimestamp());
        alertData.put("updatedAt", FieldValue.serverTimestamp());

        Map<String, Object> reportUpdate = new HashMap<>();
        reportUpdate.put("status", DiseaseAlert.STATUS_VERIFIED);
        reportUpdate.put("severity", normalizeSeverity(severity));
        putIfNonEmpty(reportUpdate, "adminNote", clamp(adminNote, 500));
        reportUpdate.put("updatedAt", FieldValue.serverTimestamp());

        WriteBatch batch = firestore.batch();
        batch.set(alertRef, alertData);
        batch.update(reportRef, reportUpdate);
        batch.commit()
                .addOnSuccessListener(v -> callback.onSuccess(alertId))
                .addOnFailureListener(e -> {
                    logError("VERIFY_BATCH", COL_ALERTS + "/" + alertId, e);
                    callback.onError(safeErr(e));
                });
    }

    public void rejectReport(String reportId, String adminNote, ActionCallback callback) {
        FirebaseFirestore firestore = getDb();
        if (!isSignedIn() || firestore == null) {
            callback.onError("Google Sign-In required.");
            return;
        }
        Map<String, Object> update = new HashMap<>();
        update.put("status", DiseaseAlert.STATUS_REJECTED);
        putIfNonEmpty(update, "adminNote", clamp(adminNote, 500));
        update.put("updatedAt", FieldValue.serverTimestamp());
        firestore.collection(COL_REPORTS).document(reportId).update(update)
                .addOnSuccessListener(v -> callback.onSuccess(reportId))
                .addOnFailureListener(e -> {
                    logError("UPDATE", COL_REPORTS + "/" + reportId, e);
                    callback.onError(safeErr(e));
                });
    }

    public void resolveVerifiedAlert(String alertId, ActionCallback callback) {
        FirebaseFirestore firestore = getDb();
        if (!isSignedIn() || firestore == null) {
            callback.onError("Google Sign-In required.");
            return;
        }
        Map<String, Object> update = new HashMap<>();
        update.put("status", DiseaseAlert.STATUS_RESOLVED);
        update.put("updatedAt", FieldValue.serverTimestamp());
        firestore.collection(COL_ALERTS).document(alertId).update(update)
                .addOnSuccessListener(v -> callback.onSuccess(alertId))
                .addOnFailureListener(e -> {
                    logError("UPDATE", COL_ALERTS + "/" + alertId, e);
                    callback.onError(safeErr(e));
                });
    }

    private List<DiseaseAlert> parseSnapshot(QuerySnapshot snap, boolean isPublicAlert) {
        List<DiseaseAlert> out = new ArrayList<>();
        if (snap == null) return out;
        for (DocumentSnapshot doc : snap.getDocuments()) {
            Double lat = doc.getDouble("latitude");
            Double lon = doc.getDouble("longitude");
            Timestamp created = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
            Timestamp verified = doc.getTimestamp("verifiedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
            long createdMs = created != null ? created.toDate().getTime() : System.currentTimeMillis();
            long verifiedMs = verified != null ? verified.toDate().getTime() : 0L;
            String defaultStatus = isPublicAlert ? DiseaseAlert.STATUS_VERIFIED : DiseaseAlert.STATUS_PENDING;
            out.add(new DiseaseAlert(
                    -1L,
                    doc.getId(),
                    safe(doc.getString("reporterUid")),
                    safe(doc.getString("state")),
                    safe(doc.getString("district")),
                    safe(doc.getString("cropName")),
                    safe(doc.getString("diseaseName")),
                    normalizeSeverity(doc.getString("severity")),
                    safe(doc.getString("affectedArea")),
                    safe(doc.getString("description")),
                    lat,
                    lon,
                    "",
                    safe(doc.getString("photoThumbnailBase64")),
                    safe(doc.getString("symptoms")),
                    safe(doc.getString("preventiveMeasures")),
                    createdMs,
                    "",
                    safeOr(doc.getString("status"), defaultStatus),
                    safe(doc.getString("verifiedByUid")),
                    verifiedMs,
                    safe(doc.getString("adminNote")),
                    true
            ));
        }
        return out;
    }

    private static String normalizeSeverity(String raw) {
        if (raw == null) return "MODERATE";
        String u = raw.trim().toUpperCase();
        if ("HIGH".equals(u) || "LOW".equals(u)) return u;
        return "MODERATE";
    }

    private static void putIfNonEmpty(Map<String, Object> m, String key, String value) {
        if (value != null && !value.isEmpty()) m.put(key, value);
    }

    private static String clamp(String raw, int max) {
        if (raw == null) return "";
        String t = raw.trim();
        return t.length() > max ? t.substring(0, max) : t;
    }

    private static String safe(String s) {
        return s != null ? s : "";
    }

    private static String safeOr(String s, String fallback) {
        return (s != null && !s.trim().isEmpty()) ? s.trim() : fallback;
    }

    private static String safeErr(Exception e) {
        return e.getLocalizedMessage() != null ? e.getLocalizedMessage() : e.getClass().getSimpleName();
    }

    private void logError(String op, String path, Exception e) {
        Log.e(TAG, "Firestore " + op + " failed on " + path + " (uid=" + getCurrentUid() + ")", e);
    }
}
