package com.example.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;

import com.example.model.CropItem;
import com.example.model.DiseaseAlert;
import com.example.model.DiseaseScan;
import com.example.model.Farmer;
import com.example.model.FinanceEntry;
import com.example.model.IrrigationPlan;
import com.example.model.MarketplaceItem;
import com.example.model.ReminderItem;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class KisaanRepository {
    private static final Pattern TEN_DIGIT_PHONE = Pattern.compile("^[0-9]{10}$");
    private final KisaanDbHelper dbHelper;

    public KisaanRepository(Context context) {
        this.dbHelper = KisaanDbHelper.getInstance(context);
    }

    public static boolean isValidPhone(String phone) {
        return phone != null && TEN_DIGIT_PHONE.matcher(phone.trim()).matches();
    }

    // ---- Farmers ----

    public long registerFarmer(String fullName, String phone, String state,
                               String district, String languageCode) {
        String cleanName = fullName != null ? fullName.trim() : "";
        String cleanPhone = phone != null ? phone.trim() : "";
        if (cleanName.length() < 2) {
            throw new IllegalArgumentException("NAME_INVALID");
        }
        if (!isValidPhone(cleanPhone)) {
            throw new IllegalArgumentException("PHONE_INVALID");
        }
        if (state == null || state.trim().isEmpty()) {
            throw new IllegalArgumentException("STATE_INVALID");
        }
        if (district == null || district.trim().isEmpty()) {
            throw new IllegalArgumentException("DISTRICT_INVALID");
        }
        String cleanLang = (languageCode == null || languageCode.trim().isEmpty()) ? "en" : languageCode.trim();

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("full_name", cleanName);
        cv.put("phone", cleanPhone);
        cv.put("state", state.trim());
        cv.put("district", district.trim());
        cv.put("language_code", cleanLang);
        cv.put("created_at", System.currentTimeMillis());

        try {
            return db.insertOrThrow(KisaanDbHelper.T_FARMERS, null, cv);
        } catch (SQLiteConstraintException e) {
            return -2L; // Duplicate phone
        }
    }

    public Farmer findFarmerByPhone(String phone) {
        if (!isValidPhone(phone)) return null;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(KisaanDbHelper.T_FARMERS, null,
                "phone = ?", new String[]{phone.trim()}, null, null, null)) {
            if (c.moveToFirst()) return readFarmer(c);
        }
        return null;
    }

    public Farmer findFarmerById(long id) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(KisaanDbHelper.T_FARMERS, null,
                "id = ?", new String[]{String.valueOf(id)}, null, null, null)) {
            if (c.moveToFirst()) return readFarmer(c);
        }
        return null;
    }

    public void updateFarmerLanguage(long farmerId, String languageCode) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("language_code", languageCode != null ? languageCode : "en");
        db.update(KisaanDbHelper.T_FARMERS, cv, "id = ?", new String[]{String.valueOf(farmerId)});
    }

    public boolean updateFarmerProfile(long farmerId, String fullName, String state,
                                       String district, String languageCode) {
        String cleanName = fullName != null ? fullName.trim() : "";
        if (cleanName.length() < 2) throw new IllegalArgumentException("NAME_INVALID");
        if (state == null || state.trim().isEmpty()) throw new IllegalArgumentException("STATE_INVALID");
        if (district == null || district.trim().isEmpty()) throw new IllegalArgumentException("DISTRICT_INVALID");
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("full_name", cleanName);
        cv.put("state", state.trim());
        cv.put("district", district.trim());
        cv.put("language_code", (languageCode == null || languageCode.trim().isEmpty()) ? "en" : languageCode.trim());
        return db.update(KisaanDbHelper.T_FARMERS, cv, "id = ?", new String[]{String.valueOf(farmerId)}) == 1;
    }

    public List<Farmer> getAllFarmers() {
        List<Farmer> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(KisaanDbHelper.T_FARMERS, null,
                null, null, null, null, "created_at DESC")) {
            while (c.moveToNext()) list.add(readFarmer(c));
        }
        return list;
    }

    public int deleteFarmer(long farmerId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        return db.delete(KisaanDbHelper.T_FARMERS, "id = ?", new String[]{String.valueOf(farmerId)});
    }

    private Farmer readFarmer(Cursor c) {
        return new Farmer(
                c.getLong(c.getColumnIndexOrThrow("id")),
                c.getString(c.getColumnIndexOrThrow("full_name")),
                c.getString(c.getColumnIndexOrThrow("phone")),
                c.getString(c.getColumnIndexOrThrow("state")),
                c.getString(c.getColumnIndexOrThrow("district")),
                c.getString(c.getColumnIndexOrThrow("language_code")),
                c.getLong(c.getColumnIndexOrThrow("created_at"))
        );
    }

    // ---- Crops ----

    public long addCrop(long farmerId, String name, String variety, double areaAcres,
                        String stage, String plantedDate, String notes) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("farmer_id", farmerId);
        cv.put("name", name.trim());
        cv.put("variety", variety != null ? variety.trim() : "");
        cv.put("area_acres", areaAcres);
        cv.put("stage", stage.trim());
        cv.put("planted_date", plantedDate.trim());
        cv.put("notes", notes != null ? notes.trim() : "");
        cv.put("created_at", System.currentTimeMillis());
        return db.insert(KisaanDbHelper.T_CROPS, null, cv);
    }

    public void updateCropStage(long cropId, String stage) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("stage", stage.trim());
        db.update(KisaanDbHelper.T_CROPS, cv, "id = ?", new String[]{String.valueOf(cropId)});
    }

    public void updateCrop(long cropId, long farmerId, String name, String variety,
                           double areaAcres, String stage, String plantedDate, String notes) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("name", name.trim());
        cv.put("variety", variety != null ? variety.trim() : "");
        cv.put("area_acres", areaAcres);
        cv.put("stage", stage.trim());
        cv.put("planted_date", plantedDate.trim());
        cv.put("notes", notes != null ? notes.trim() : "");
        db.update(KisaanDbHelper.T_CROPS, cv, "id = ? AND farmer_id = ?",
                new String[]{String.valueOf(cropId), String.valueOf(farmerId)});
    }

    public double getTotalAreaAcres(long farmerId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT COALESCE(SUM(area_acres), 0) FROM " + KisaanDbHelper.T_CROPS + " WHERE farmer_id = ?",
                new String[]{String.valueOf(farmerId)})) {
            if (c.moveToFirst()) return c.getDouble(0);
        }
        return 0.0;
    }

    public void deleteCrop(long cropId, long farmerId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.delete(KisaanDbHelper.T_CROPS, "id = ? AND farmer_id = ?",
                new String[]{String.valueOf(cropId), String.valueOf(farmerId)});
    }

    public List<CropItem> getCropsForFarmer(long farmerId) {
        List<CropItem> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(KisaanDbHelper.T_CROPS, null,
                "farmer_id = ?", new String[]{String.valueOf(farmerId)}, null, null, "created_at DESC")) {
            while (c.moveToNext()) {
                list.add(new CropItem(
                        c.getLong(c.getColumnIndexOrThrow("id")),
                        c.getLong(c.getColumnIndexOrThrow("farmer_id")),
                        c.getString(c.getColumnIndexOrThrow("name")),
                        c.getString(c.getColumnIndexOrThrow("variety")),
                        c.getDouble(c.getColumnIndexOrThrow("area_acres")),
                        c.getString(c.getColumnIndexOrThrow("stage")),
                        c.getString(c.getColumnIndexOrThrow("planted_date")),
                        c.getString(c.getColumnIndexOrThrow("notes")),
                        c.getLong(c.getColumnIndexOrThrow("created_at"))
                ));
            }
        }
        return list;
    }

    // ---- Farm Finance ----

    public long addFinanceEntry(long farmerId, String type, String category, String title,
                                double amount, String entryDate, String notes) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("farmer_id", farmerId);
        cv.put("type", FinanceEntry.TYPE_INCOME.equals(type) ? FinanceEntry.TYPE_INCOME : FinanceEntry.TYPE_EXPENSE);
        cv.put("category", category.trim());
        cv.put("title", title.trim());
        cv.put("amount", amount);
        cv.put("entry_date", entryDate.trim());
        cv.put("notes", notes != null ? notes.trim() : "");
        return db.insert(KisaanDbHelper.T_FINANCE, null, cv);
    }

    public void updateFinanceEntry(long id, long farmerId, String type, String category,
                                   String title, double amount, String entryDate, String notes) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("type", FinanceEntry.TYPE_INCOME.equals(type) ? FinanceEntry.TYPE_INCOME : FinanceEntry.TYPE_EXPENSE);
        cv.put("category", category.trim());
        cv.put("title", title.trim());
        cv.put("amount", amount);
        cv.put("entry_date", entryDate.trim());
        cv.put("notes", notes != null ? notes.trim() : "");
        db.update(KisaanDbHelper.T_FINANCE, cv, "id = ? AND farmer_id = ?",
                new String[]{String.valueOf(id), String.valueOf(farmerId)});
    }

    public void deleteFinanceEntry(long id, long farmerId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.delete(KisaanDbHelper.T_FINANCE, "id = ? AND farmer_id = ?",
                new String[]{String.valueOf(id), String.valueOf(farmerId)});
    }

    public List<FinanceEntry> getFinanceEntries(long farmerId, String filterType) {
        List<FinanceEntry> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String where = "farmer_id = ?";
        String[] args = new String[]{String.valueOf(farmerId)};
        if (FinanceEntry.TYPE_INCOME.equals(filterType) || FinanceEntry.TYPE_EXPENSE.equals(filterType)) {
            where = "farmer_id = ? AND type = ?";
            args = new String[]{String.valueOf(farmerId), filterType};
        }
        try (Cursor c = db.query(KisaanDbHelper.T_FINANCE, null,
                where, args, null, null, "entry_date DESC, id DESC")) {
            while (c.moveToNext()) {
                list.add(new FinanceEntry(
                        c.getLong(c.getColumnIndexOrThrow("id")),
                        c.getLong(c.getColumnIndexOrThrow("farmer_id")),
                        c.getString(c.getColumnIndexOrThrow("type")),
                        c.getString(c.getColumnIndexOrThrow("category")),
                        c.getString(c.getColumnIndexOrThrow("title")),
                        c.getDouble(c.getColumnIndexOrThrow("amount")),
                        c.getString(c.getColumnIndexOrThrow("entry_date")),
                        c.getString(c.getColumnIndexOrThrow("notes"))
                ));
            }
        }
        return list;
    }

    public double getFinanceTotalByType(long farmerId, String type) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT COALESCE(SUM(amount), 0) FROM " + KisaanDbHelper.T_FINANCE
                        + " WHERE farmer_id = ? AND type = ?",
                new String[]{String.valueOf(farmerId), type})) {
            if (c.moveToFirst()) return c.getDouble(0);
        }
        return 0.0;
    }

    // ---- Reminders ----

    public long addReminder(long farmerId, String title, String category, long dueTimestamp, String notes) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("farmer_id", farmerId);
        cv.put("title", title.trim());
        cv.put("category", category.trim());
        cv.put("due_timestamp", dueTimestamp);
        cv.put("completed", 0);
        cv.put("notes", notes != null ? notes.trim() : "");
        return db.insert(KisaanDbHelper.T_REMINDERS, null, cv);
    }

    public void setReminderCompleted(long id, long farmerId, boolean completed) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("completed", completed ? 1 : 0);
        db.update(KisaanDbHelper.T_REMINDERS, cv, "id = ? AND farmer_id = ?",
                new String[]{String.valueOf(id), String.valueOf(farmerId)});
    }

    public void deleteReminder(long id, long farmerId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.delete(KisaanDbHelper.T_REMINDERS, "id = ? AND farmer_id = ?",
                new String[]{String.valueOf(id), String.valueOf(farmerId)});
    }

    public List<ReminderItem> getReminders(long farmerId) {
        List<ReminderItem> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(KisaanDbHelper.T_REMINDERS, null,
                "farmer_id = ?", new String[]{String.valueOf(farmerId)},
                null, null, "completed ASC, due_timestamp ASC")) {
            while (c.moveToNext()) {
                list.add(new ReminderItem(
                        c.getLong(c.getColumnIndexOrThrow("id")),
                        c.getLong(c.getColumnIndexOrThrow("farmer_id")),
                        c.getString(c.getColumnIndexOrThrow("title")),
                        c.getString(c.getColumnIndexOrThrow("category")),
                        c.getLong(c.getColumnIndexOrThrow("due_timestamp")),
                        c.getInt(c.getColumnIndexOrThrow("completed")) == 1,
                        c.getString(c.getColumnIndexOrThrow("notes"))
                ));
            }
        }
        return list;
    }

    // ---- Disease Alerts ----

    /** Farmer-submitted reports always start as PENDING until an authorized admin verifies them. */
    public long addDiseaseAlert(String state, String district, String cropName, String diseaseName,
                                String severity, String description, String reportedByPhone) {
        return addDiseaseReport(state, district, cropName, diseaseName, severity, "", description,
                null, null, "", "", "", "", reportedByPhone, false);
    }

    public long addDiseaseReport(String state, String district, String cropName, String diseaseName,
                                 String severity, String affectedArea, String description,
                                 Double latitude, Double longitude, String photoPath,
                                 String photoThumbnailBase64, String firestoreId, String reporterUid,
                                 String reportedByPhone, boolean syncedToCloud) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("firestore_id", firestoreId != null ? firestoreId.trim() : "");
        cv.put("reporter_uid", reporterUid != null ? reporterUid.trim() : "");
        cv.put("state", state.trim());
        cv.put("district", district.trim());
        cv.put("crop_name", cropName.trim());
        cv.put("disease_name", diseaseName.trim());
        cv.put("severity", severity != null && !severity.trim().isEmpty() ? severity.trim().toUpperCase() : "MODERATE");
        cv.put("affected_area", affectedArea != null ? affectedArea.trim() : "");
        cv.put("description", description != null ? description.trim() : "");
        if (latitude != null && longitude != null) {
            cv.put("latitude", latitude);
            cv.put("longitude", longitude);
        }
        cv.put("photo_path", photoPath != null ? photoPath.trim() : "");
        cv.put("photo_thumbnail_b64", photoThumbnailBase64 != null ? photoThumbnailBase64 : "");
        cv.put("reported_at", System.currentTimeMillis());
        cv.put("reported_by_phone", reportedByPhone != null ? reportedByPhone.trim() : "");
        cv.put("status", DiseaseAlert.STATUS_PENDING);
        cv.put("synced_to_cloud", syncedToCloud ? 1 : 0);
        return db.insert(KisaanDbHelper.T_ALERTS, null, cv);
    }

    public long upsertCloudAlert(DiseaseAlert alert) {
        if (alert == null || alert.firestoreId == null || alert.firestoreId.trim().isEmpty()) {
            return -1L;
        }
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("firestore_id", alert.firestoreId.trim());
        cv.put("reporter_uid", alert.reporterUid);
        cv.put("state", alert.state);
        cv.put("district", alert.district);
        cv.put("crop_name", alert.cropName);
        cv.put("disease_name", alert.diseaseName);
        cv.put("severity", alert.severity);
        cv.put("affected_area", alert.affectedArea);
        cv.put("description", alert.description);
        if (alert.hasCoordinates()) {
            cv.put("latitude", alert.latitude);
            cv.put("longitude", alert.longitude);
        }
        if (alert.photoPath != null && !alert.photoPath.isEmpty()) {
            cv.put("photo_path", alert.photoPath);
        }
        if (alert.photoThumbnailBase64 != null && !alert.photoThumbnailBase64.isEmpty()) {
            cv.put("photo_thumbnail_b64", alert.photoThumbnailBase64);
        }
        cv.put("symptoms", alert.symptoms);
        cv.put("preventive_measures", alert.preventiveMeasures);
        cv.put("reported_at", alert.reportedAt > 0 ? alert.reportedAt : System.currentTimeMillis());
        cv.put("status", alert.status);
        cv.put("verified_by", alert.verifiedBy);
        cv.put("verified_at", alert.verifiedAt);
        cv.put("admin_note", alert.adminNote);
        cv.put("synced_to_cloud", 1);

        try (Cursor c = db.query(KisaanDbHelper.T_ALERTS, new String[]{"id"},
                "firestore_id = ?", new String[]{alert.firestoreId.trim()}, null, null, null)) {
            if (c.moveToFirst()) {
                long existingId = c.getLong(0);
                db.update(KisaanDbHelper.T_ALERTS, cv, "id = ?", new String[]{String.valueOf(existingId)});
                return existingId;
            }
        }
        cv.put("reported_by_phone", "");
        return db.insert(KisaanDbHelper.T_ALERTS, null, cv);
    }

    public DiseaseAlert findAlertById(long alertId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(KisaanDbHelper.T_ALERTS, null,
                "id = ?", new String[]{String.valueOf(alertId)}, null, null, null)) {
            if (c.moveToFirst()) return readAlert(c);
        }
        return null;
    }

    public List<DiseaseAlert> getDiseaseAlerts(String stateFilter, String districtFilter) {
        List<DiseaseAlert> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String where = null;
        List<String> args = new ArrayList<>();
        if (stateFilter != null && !stateFilter.trim().isEmpty()) {
            where = "state = ?";
            args.add(stateFilter.trim());
            if (districtFilter != null && !districtFilter.trim().isEmpty()) {
                where += " AND district = ?";
                args.add(districtFilter.trim());
            }
        }
        try (Cursor c = db.query(KisaanDbHelper.T_ALERTS, null,
                where, args.isEmpty() ? null : args.toArray(new String[0]),
                null, null, "reported_at DESC")) {
            while (c.moveToNext()) {
                list.add(readAlert(c));
            }
        }
        return list;
    }

    public List<DiseaseAlert> getVerifiedAlerts(String stateFilter, String districtFilter) {
        List<DiseaseAlert> out = new ArrayList<>();
        for (DiseaseAlert a : getDiseaseAlerts(stateFilter, districtFilter)) {
            if (a.isVerified()) out.add(a);
        }
        return out;
    }

    public List<DiseaseAlert> getUnverifiedSubmissions(String stateFilter, String districtFilter) {
        List<DiseaseAlert> out = new ArrayList<>();
        for (DiseaseAlert a : getDiseaseAlerts(stateFilter, districtFilter)) {
            if (!a.isVerified() && !a.isResolved()) out.add(a);
        }
        return out;
    }

    public int countActiveAlertsInDistrict(String state, String district) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT COUNT(*) FROM " + KisaanDbHelper.T_ALERTS
                        + " WHERE (status = 'VERIFIED' OR status = 'ACTIVE') AND state = ? AND district = ?",
                new String[]{state != null ? state : "", district != null ? district : ""})) {
            if (c.moveToFirst()) return c.getInt(0);
        }
        return 0;
    }

    public void updateAlertStatus(long alertId, String status) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("status", status);
        db.update(KisaanDbHelper.T_ALERTS, cv, "id = ?", new String[]{String.valueOf(alertId)});
    }

    public void verifyDiseaseAlert(long alertId, String severity, String symptoms,
                                   String preventiveMeasures, String verifiedBy) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("status", DiseaseAlert.STATUS_VERIFIED);
        if (severity != null && !severity.trim().isEmpty()) {
            cv.put("severity", severity.trim().toUpperCase());
        }
        cv.put("symptoms", symptoms != null ? symptoms.trim() : "");
        cv.put("preventive_measures", preventiveMeasures != null ? preventiveMeasures.trim() : "");
        cv.put("verified_by", verifiedBy != null ? verifiedBy.trim() : "Admin");
        cv.put("verified_at", System.currentTimeMillis());
        db.update(KisaanDbHelper.T_ALERTS, cv, "id = ?", new String[]{String.valueOf(alertId)});
    }

    public void rejectDiseaseAlert(long alertId, String adminNote) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("status", DiseaseAlert.STATUS_REJECTED);
        cv.put("admin_note", adminNote != null ? adminNote.trim() : "");
        db.update(KisaanDbHelper.T_ALERTS, cv, "id = ?", new String[]{String.valueOf(alertId)});
    }

    public void markAlertCloudSynced(long alertId, String firestoreId, String reporterUid) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("firestore_id", firestoreId != null ? firestoreId : "");
        cv.put("reporter_uid", reporterUid != null ? reporterUid : "");
        cv.put("synced_to_cloud", 1);
        db.update(KisaanDbHelper.T_ALERTS, cv, "id = ?", new String[]{String.valueOf(alertId)});
    }

    public void updateDiseaseAlert(long alertId, String cropName, String diseaseName,
                                   String severity, String description) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("crop_name", cropName.trim());
        cv.put("disease_name", diseaseName.trim());
        cv.put("severity", severity.trim());
        cv.put("description", description != null ? description.trim() : "");
        db.update(KisaanDbHelper.T_ALERTS, cv, "id = ?", new String[]{String.valueOf(alertId)});
    }

    public void deleteAlert(long alertId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.delete(KisaanDbHelper.T_ALERTS, "id = ?", new String[]{String.valueOf(alertId)});
    }

    private DiseaseAlert readAlert(Cursor c) {
        int latIdx = c.getColumnIndex("latitude");
        int lonIdx = c.getColumnIndex("longitude");
        Double lat = (latIdx >= 0 && !c.isNull(latIdx)) ? c.getDouble(latIdx) : null;
        Double lon = (lonIdx >= 0 && !c.isNull(lonIdx)) ? c.getDouble(lonIdx) : null;
        return new DiseaseAlert(
                c.getLong(c.getColumnIndexOrThrow("id")),
                safeStr(c, "firestore_id"),
                safeStr(c, "reporter_uid"),
                c.getString(c.getColumnIndexOrThrow("state")),
                c.getString(c.getColumnIndexOrThrow("district")),
                c.getString(c.getColumnIndexOrThrow("crop_name")),
                c.getString(c.getColumnIndexOrThrow("disease_name")),
                c.getString(c.getColumnIndexOrThrow("severity")),
                safeStr(c, "affected_area"),
                safeStr(c, "description"),
                lat,
                lon,
                safeStr(c, "photo_path"),
                safeStr(c, "photo_thumbnail_b64"),
                safeStr(c, "symptoms"),
                safeStr(c, "preventive_measures"),
                c.getLong(c.getColumnIndexOrThrow("reported_at")),
                safeStr(c, "reported_by_phone"),
                c.getString(c.getColumnIndexOrThrow("status")),
                safeStr(c, "verified_by"),
                safeLong(c, "verified_at"),
                safeStr(c, "admin_note"),
                safeInt(c, "synced_to_cloud") == 1
        );
    }

    private static String safeStr(Cursor c, String col) {
        int idx = c.getColumnIndex(col);
        return (idx >= 0 && !c.isNull(idx)) ? c.getString(idx) : "";
    }

    private static long safeLong(Cursor c, String col) {
        int idx = c.getColumnIndex(col);
        return (idx >= 0 && !c.isNull(idx)) ? c.getLong(idx) : 0L;
    }

    private static int safeInt(Cursor c, String col) {
        int idx = c.getColumnIndex(col);
        return (idx >= 0 && !c.isNull(idx)) ? c.getInt(idx) : 0;
    }

    // ---- Disease Scans ----

    public long saveDiseaseScan(long farmerId, String predictedLabel, String cropName,
                                String conditionName, float confidence, String topPredictions,
                                String advice, String imagePath) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("farmer_id", farmerId);
        cv.put("predicted_label", predictedLabel);
        cv.put("crop_name", cropName);
        cv.put("condition_name", conditionName);
        cv.put("confidence", confidence);
        cv.put("top_predictions", topPredictions != null ? topPredictions : "");
        cv.put("advice", advice != null ? advice : "");
        cv.put("image_path", imagePath != null ? imagePath : "");
        cv.put("scanned_at", System.currentTimeMillis());
        return db.insert(KisaanDbHelper.T_SCANS, null, cv);
    }

    public List<DiseaseScan> getScansForFarmer(long farmerId) {
        List<DiseaseScan> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(KisaanDbHelper.T_SCANS, null,
                "farmer_id = ?", new String[]{String.valueOf(farmerId)},
                null, null, "scanned_at DESC")) {
            while (c.moveToNext()) list.add(readScan(c));
        }
        return list;
    }

    public List<DiseaseScan> getAllScans() {
        List<DiseaseScan> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(KisaanDbHelper.T_SCANS, null,
                null, null, null, null, "scanned_at DESC")) {
            while (c.moveToNext()) list.add(readScan(c));
        }
        return list;
    }

    public DiseaseScan findScanById(long scanId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(KisaanDbHelper.T_SCANS, null,
                "id = ?", new String[]{String.valueOf(scanId)}, null, null, null)) {
            if (c.moveToFirst()) return readScan(c);
        }
        return null;
    }

    public void deleteScan(long scanId, long farmerId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.delete(KisaanDbHelper.T_SCANS, "id = ? AND farmer_id = ?",
                new String[]{String.valueOf(scanId), String.valueOf(farmerId)});
    }

    private DiseaseScan readScan(Cursor c) {
        return new DiseaseScan(
                c.getLong(c.getColumnIndexOrThrow("id")),
                c.getLong(c.getColumnIndexOrThrow("farmer_id")),
                c.getString(c.getColumnIndexOrThrow("predicted_label")),
                c.getString(c.getColumnIndexOrThrow("crop_name")),
                c.getString(c.getColumnIndexOrThrow("condition_name")),
                c.getFloat(c.getColumnIndexOrThrow("confidence")),
                c.getString(c.getColumnIndexOrThrow("top_predictions")),
                c.getString(c.getColumnIndexOrThrow("advice")),
                c.getString(c.getColumnIndexOrThrow("image_path")),
                c.getLong(c.getColumnIndexOrThrow("scanned_at"))
        );
    }

    // ---- Marketplace ----

    public long addMarketplaceItem(long sellerId, String sellerName, String sellerPhone,
                                   String title, String category, double priceInr, String unit,
                                   String state, String district, String description) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("seller_farmer_id", sellerId);
        cv.put("seller_name", sellerName.trim());
        cv.put("seller_phone", sellerPhone.trim());
        cv.put("title", title.trim());
        cv.put("category", category.trim());
        cv.put("price_inr", priceInr);
        cv.put("unit", unit.trim());
        cv.put("state", state.trim());
        cv.put("district", district.trim());
        cv.put("description", description != null ? description.trim() : "");
        cv.put("created_at", System.currentTimeMillis());
        cv.put("status", "ACTIVE");
        return db.insert(KisaanDbHelper.T_MARKET, null, cv);
    }

    public List<MarketplaceItem> getMarketplaceItems(String categoryFilter, String searchQuery) {
        List<MarketplaceItem> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        StringBuilder where = new StringBuilder("1=1");
        List<String> args = new ArrayList<>();
        if (categoryFilter != null && !categoryFilter.isEmpty() && !"All".equalsIgnoreCase(categoryFilter)) {
            where.append(" AND category = ?");
            args.add(categoryFilter);
        }
        if (searchQuery != null && !searchQuery.trim().isEmpty()) {
            where.append(" AND (LOWER(title) LIKE ? OR LOWER(district) LIKE ? OR LOWER(description) LIKE ?)");
            String like = "%" + searchQuery.trim().toLowerCase() + "%";
            args.add(like);
            args.add(like);
            args.add(like);
        }
        try (Cursor c = db.query(KisaanDbHelper.T_MARKET, null,
                where.toString(), args.isEmpty() ? null : args.toArray(new String[0]),
                null, null, "created_at DESC")) {
            while (c.moveToNext()) {
                list.add(new MarketplaceItem(
                        c.getLong(c.getColumnIndexOrThrow("id")),
                        c.getLong(c.getColumnIndexOrThrow("seller_farmer_id")),
                        c.getString(c.getColumnIndexOrThrow("seller_name")),
                        c.getString(c.getColumnIndexOrThrow("seller_phone")),
                        c.getString(c.getColumnIndexOrThrow("title")),
                        c.getString(c.getColumnIndexOrThrow("category")),
                        c.getDouble(c.getColumnIndexOrThrow("price_inr")),
                        c.getString(c.getColumnIndexOrThrow("unit")),
                        c.getString(c.getColumnIndexOrThrow("state")),
                        c.getString(c.getColumnIndexOrThrow("district")),
                        c.getString(c.getColumnIndexOrThrow("description")),
                        c.getLong(c.getColumnIndexOrThrow("created_at")),
                        c.getString(c.getColumnIndexOrThrow("status"))
                ));
            }
        }
        return list;
    }

    public void updateMarketplaceStatus(long id, String status) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("status", status);
        db.update(KisaanDbHelper.T_MARKET, cv, "id = ?", new String[]{String.valueOf(id)});
    }

    public void deleteMarketplaceItem(long id) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.delete(KisaanDbHelper.T_MARKET, "id = ?", new String[]{String.valueOf(id)});
    }

    // ---- Irrigation Plans ----

    public long saveIrrigationPlan(long farmerId, String cropName, String soilType,
                                   double areaAcres, double waterLiters, int intervalDays,
                                   String method) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("farmer_id", farmerId);
        cv.put("crop_name", cropName);
        cv.put("soil_type", soilType);
        cv.put("area_acres", areaAcres);
        cv.put("water_liters_per_cycle", waterLiters);
        cv.put("interval_days", intervalDays);
        cv.put("recommended_method", method);
        cv.put("created_at", System.currentTimeMillis());
        return db.insert(KisaanDbHelper.T_IRRIGATION, null, cv);
    }

    public List<IrrigationPlan> getIrrigationPlans(long farmerId) {
        List<IrrigationPlan> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(KisaanDbHelper.T_IRRIGATION, null,
                "farmer_id = ?", new String[]{String.valueOf(farmerId)},
                null, null, "created_at DESC")) {
            while (c.moveToNext()) {
                list.add(new IrrigationPlan(
                        c.getLong(c.getColumnIndexOrThrow("id")),
                        c.getLong(c.getColumnIndexOrThrow("farmer_id")),
                        c.getString(c.getColumnIndexOrThrow("crop_name")),
                        c.getString(c.getColumnIndexOrThrow("soil_type")),
                        c.getDouble(c.getColumnIndexOrThrow("area_acres")),
                        c.getDouble(c.getColumnIndexOrThrow("water_liters_per_cycle")),
                        c.getInt(c.getColumnIndexOrThrow("interval_days")),
                        c.getString(c.getColumnIndexOrThrow("recommended_method")),
                        c.getLong(c.getColumnIndexOrThrow("created_at"))
                ));
            }
        }
        return list;
    }

    public void deleteIrrigationPlan(long id, long farmerId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.delete(KisaanDbHelper.T_IRRIGATION, "id = ? AND farmer_id = ?",
                new String[]{String.valueOf(id), String.valueOf(farmerId)});
    }

    // ---- Admin Auth (First-Run Claim + PBKDF2-HMAC-SHA256) ----

    public boolean isAdminConfigured() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + KisaanDbHelper.T_ADMIN + " WHERE id = 1", null)) {
            return c.moveToFirst() && c.getInt(0) > 0;
        }
    }

    public boolean claimAdminAccount(String username, char[] passcode) {
        if (isAdminConfigured()) return false;
        String cleanUser = username != null ? username.trim() : "";
        if (cleanUser.length() < 3 || passcode == null || passcode.length < 6) {
            throw new IllegalArgumentException("Admin username min 3 chars, passcode min 6 chars.");
        }
        String salt = SecurityUtils.generateSaltBase64();
        String hash = SecurityUtils.hashPasscode(passcode, salt);
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("id", 1);
        cv.put("username", cleanUser);
        cv.put("password_salt", salt);
        cv.put("password_hash", hash);
        cv.put("updated_at", System.currentTimeMillis());
        long row = db.insertWithOnConflict(KisaanDbHelper.T_ADMIN, null, cv, SQLiteDatabase.CONFLICT_IGNORE);
        return row != -1L;
    }

    public boolean verifyAdminLogin(String username, char[] passcode) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(KisaanDbHelper.T_ADMIN, null,
                "id = 1", null, null, null, null)) {
            if (!c.moveToFirst()) return false;
            String storedUser = c.getString(c.getColumnIndexOrThrow("username"));
            String salt = c.getString(c.getColumnIndexOrThrow("password_salt"));
            String hash = c.getString(c.getColumnIndexOrThrow("password_hash"));
            if (!storedUser.equals(username != null ? username.trim() : "")) return false;
            return SecurityUtils.verifyPasscode(passcode, salt, hash);
        }
    }

    public boolean rotateAdminPasscode(char[] currentPasscode, char[] newPasscode) {
        if (newPasscode == null || newPasscode.length < 6) return false;
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        try (Cursor c = db.query(KisaanDbHelper.T_ADMIN, null, "id = 1", null, null, null, null)) {
            if (!c.moveToFirst()) return false;
            String salt = c.getString(c.getColumnIndexOrThrow("password_salt"));
            String hash = c.getString(c.getColumnIndexOrThrow("password_hash"));
            if (!SecurityUtils.verifyPasscode(currentPasscode, salt, hash)) return false;
        }
        String newSalt = SecurityUtils.generateSaltBase64();
        String newHash = SecurityUtils.hashPasscode(newPasscode, newSalt);
        ContentValues cv = new ContentValues();
        cv.put("password_salt", newSalt);
        cv.put("password_hash", newHash);
        cv.put("updated_at", System.currentTimeMillis());
        return db.update(KisaanDbHelper.T_ADMIN, cv, "id = 1", null) == 1;
    }

    // ---- Admin Aggregate Metrics ----

    public int countTable(String tableName) {
        String allowed;
        switch (tableName) {
            case KisaanDbHelper.T_FARMERS:
            case KisaanDbHelper.T_CROPS:
            case KisaanDbHelper.T_SCANS:
            case KisaanDbHelper.T_ALERTS:
            case KisaanDbHelper.T_MARKET:
            case KisaanDbHelper.T_REMINDERS:
                allowed = tableName;
                break;
            default:
                throw new IllegalArgumentException("Invalid table");
        }
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + allowed, null)) {
            if (c.moveToFirst()) return c.getInt(0);
        }
        return 0;
    }

    public double sumTotalFinanceVolume() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT COALESCE(SUM(amount), 0) FROM " + KisaanDbHelper.T_FINANCE, null)) {
            if (c.moveToFirst()) return c.getDouble(0);
        }
        return 0.0;
    }
}
