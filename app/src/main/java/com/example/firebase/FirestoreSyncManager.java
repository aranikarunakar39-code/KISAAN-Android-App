package com.example.firebase;

import android.content.Context;
import android.util.Log;

import com.example.R;
import com.example.data.KisaanRepository;
import com.example.data.LocaleHelper;
import com.example.model.CropItem;
import com.example.model.DiseaseScan;
import com.example.model.Farmer;
import com.example.model.FinanceEntry;
import com.example.model.ReminderItem;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Syncs local SQLite farmer data to the provisioned named Firestore database.
 * Strictly requires an authenticated Google user (request.auth.uid == userId),
 * always writes FieldValue.serverTimestamp(), preserves immutable createdAt on updates,
 * and omits null optional fields to satisfy hardened firestore.rules 1:1.
 */
public class FirestoreSyncManager {
    private static final String TAG = "FirestoreSync";

    public interface SyncCallback {
        void onComplete(boolean success, int syncedCount, String errorMessage);
    }

    private final Context appContext;
    private final FirebaseFirestore db;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public FirestoreSyncManager(Context context) {
        this.appContext = context.getApplicationContext();
        String databaseId = appContext.getString(R.string.firestore_database_id);
        this.db = FirebaseFirestore.getInstance(databaseId);
    }

    private String requireUserId() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || user.getUid().trim().isEmpty()) {
            throw new IllegalStateException("Google Sign-In is required for Firestore cloud sync.");
        }
        return user.getUid();
    }

    public void backupFarmerData(KisaanRepository repo, long localFarmerId, SyncCallback callback) {
        executor.execute(() -> {
            String currentPath = "";
            try {
                String uid = requireUserId();
                Farmer farmer = repo.findFarmerById(localFarmerId);
                if (farmer == null) {
                    callback.onComplete(false, 0, "Farmer profile not found.");
                    return;
                }

                List<Task<?>> tasks = new ArrayList<>();
                int count = 0;

                // 1. Profile (/users/{uid})
                currentPath = "users/" + uid;
                Map<String, Object> profile = new HashMap<>();
                profile.put("userId", uid);
                profile.put("fullName", clamp(farmer.fullName, 100));
                profile.put("phone", farmer.phone);
                profile.put("state", clamp(farmer.state, 80));
                profile.put("district", clamp(farmer.district, 80));
                profile.put("languageCode", LocaleHelper.normalizeCode(farmer.languageCode));
                tasks.add(upsertPreservingCreatedAt(db.collection("users").document(uid), profile));
                count++;

                // 2. Crops (/users/{uid}/crops/{cropId})
                for (CropItem c : repo.getCropsForFarmer(localFarmerId)) {
                    if (c.areaAcres <= 0 || c.name == null || c.name.trim().isEmpty()) continue;
                    String docId = "crop_" + c.id;
                    currentPath = "users/" + uid + "/crops/" + docId;
                    Map<String, Object> m = new HashMap<>();
                    m.put("name", clamp(c.name, 100));
                    putIfNonEmpty(m, "variety", clamp(c.variety, 100));
                    m.put("areaAcres", c.areaAcres);
                    m.put("stage", clamp(c.stage, 60));
                    m.put("plantedDate", clamp(c.plantedDate, 30));
                    putIfNonEmpty(m, "notes", clamp(c.notes, 500));
                    tasks.add(upsertPreservingCreatedAt(
                            db.collection("users").document(uid).collection("crops").document(docId), m));
                    count++;
                }

                // 3. Finance (/users/{uid}/finance/{entryId})
                for (FinanceEntry f : repo.getFinanceEntries(localFarmerId, "ALL")) {
                    if (f.amount <= 0 || f.title == null || f.title.trim().isEmpty()) continue;
                    String type = FinanceEntry.TYPE_INCOME.equals(f.type) ? "INCOME" : "EXPENSE";
                    String docId = "fin_" + f.id;
                    currentPath = "users/" + uid + "/finance/" + docId;
                    Map<String, Object> m = new HashMap<>();
                    m.put("type", type);
                    m.put("category", clamp(f.category, 60));
                    m.put("title", clamp(f.title, 160));
                    m.put("amount", f.amount);
                    m.put("entryDate", clamp(f.entryDate, 30));
                    putIfNonEmpty(m, "notes", clamp(f.notes, 500));
                    tasks.add(upsertPreservingCreatedAt(
                            db.collection("users").document(uid).collection("finance").document(docId), m));
                    count++;
                }

                // 4. Reminders (/users/{uid}/reminders/{reminderId})
                for (ReminderItem r : repo.getReminders(localFarmerId)) {
                    if (r.dueTimestamp <= 0 || r.title == null || r.title.trim().isEmpty()) continue;
                    String docId = "rem_" + r.id;
                    currentPath = "users/" + uid + "/reminders/" + docId;
                    Map<String, Object> m = new HashMap<>();
                    m.put("title", clamp(r.title, 160));
                    m.put("category", clamp(r.category, 60));
                    m.put("triggerTimeMillis", r.dueTimestamp);
                    m.put("completed", r.completed);
                    putIfNonEmpty(m, "notes", clamp(r.notes, 500));
                    tasks.add(upsertPreservingCreatedAt(
                            db.collection("users").document(uid).collection("reminders").document(docId), m));
                    count++;
                }

                // 5. Disease Scans (/users/{uid}/scans/{scanId})
                for (DiseaseScan s : repo.getScansForFarmer(localFarmerId)) {
                    if (s.predictedLabel == null || s.predictedLabel.trim().isEmpty()) continue;
                    String docId = "scan_" + s.id;
                    currentPath = "users/" + uid + "/scans/" + docId;
                    Map<String, Object> m = new HashMap<>();
                    m.put("predictedLabel", clamp(s.predictedLabel, 160));
                    m.put("cropName", clamp(s.cropName, 100));
                    m.put("conditionName", clamp(s.conditionName, 120));
                    m.put("confidence", Math.max(0.0, Math.min(1.0, (double) s.confidence)));
                    putIfNonEmpty(m, "topPredictions", clamp(s.topPredictions, 600));
                    putIfNonEmpty(m, "advice", clamp(s.advice, 1000));
                    tasks.add(upsertPreservingCreatedAt(
                            db.collection("users").document(uid).collection("scans").document(docId), m));
                    count++;
                }

                Tasks.await(Tasks.whenAll(tasks));
                callback.onComplete(true, count, null);
            } catch (Exception e) {
                logFirestoreError(e, "WRITE", currentPath);
                callback.onComplete(false, 0,
                        e.getLocalizedMessage() != null ? e.getLocalizedMessage() : e.getClass().getSimpleName());
            }
        });
    }

    private Task<Void> upsertPreservingCreatedAt(DocumentReference ref, Map<String, Object> data) throws Exception {
        boolean exists = Tasks.await(ref.get()).exists();
        data.put("updatedAt", FieldValue.serverTimestamp());
        if (exists) {
            // Preserve immutable createdAt and userId on update
            data.remove("userId");
            return ref.update(data);
        } else {
            data.put("createdAt", FieldValue.serverTimestamp());
            return ref.set(data);
        }
    }

    private static void putIfNonEmpty(Map<String, Object> map, String key, String value) {
        if (value != null && !value.isEmpty()) {
            map.put(key, value);
        }
    }

    private static String clamp(String raw, int max) {
        if (raw == null) return "";
        String t = raw.trim();
        return t.length() > max ? t.substring(0, max) : t;
    }

    private static void logFirestoreError(Exception e, String op, String path) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String uid = user != null ? user.getUid() : "null";
        Log.e(TAG, "{\"error\":\"" + (e.getMessage() != null ? e.getMessage().replace("\"", "'") : e.getClass().getSimpleName())
                + "\",\"operationType\":\"" + op
                + "\",\"path\":\"" + path
                + "\",\"authUid\":\"" + uid + "\"}", e);
    }

    public void shutdown() {
        executor.shutdownNow();
    }
}
