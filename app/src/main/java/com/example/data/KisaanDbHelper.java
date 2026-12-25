package com.example.data;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class KisaanDbHelper extends SQLiteOpenHelper {
    public static final String DB_NAME = "kisaan_app.db";
    public static final int DB_VERSION = 2;

    public static final String T_FARMERS = "farmers";
    public static final String T_CROPS = "crops";
    public static final String T_FINANCE = "finance_entries";
    public static final String T_REMINDERS = "reminders";
    public static final String T_ALERTS = "disease_alerts";
    public static final String T_SCANS = "disease_scans";
    public static final String T_MARKET = "marketplace_items";
    public static final String T_IRRIGATION = "irrigation_plans";
    public static final String T_ADMIN = "admin_config";

    private static volatile KisaanDbHelper instance;

    public static KisaanDbHelper getInstance(Context context) {
        if (instance == null) {
            synchronized (KisaanDbHelper.class) {
                if (instance == null) {
                    instance = new KisaanDbHelper(context.getApplicationContext());
                }
            }
        }
        return instance;
    }

    public static void resetInstance(Context context) {
        synchronized (KisaanDbHelper.class) {
            if (instance != null) {
                try {
                    instance.close();
                } catch (Exception ignored) {
                }
                instance = null;
            }
            if (context != null) {
                context.deleteDatabase(DB_NAME);
            }
        }
    }

    public KisaanDbHelper(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + T_FARMERS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "full_name TEXT NOT NULL,"
                + "phone TEXT NOT NULL UNIQUE,"
                + "state TEXT NOT NULL,"
                + "district TEXT NOT NULL,"
                + "language_code TEXT NOT NULL,"
                + "created_at INTEGER NOT NULL)");

        db.execSQL("CREATE TABLE " + T_CROPS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "farmer_id INTEGER NOT NULL,"
                + "name TEXT NOT NULL,"
                + "variety TEXT,"
                + "area_acres REAL NOT NULL,"
                + "stage TEXT NOT NULL,"
                + "planted_date TEXT NOT NULL,"
                + "notes TEXT,"
                + "created_at INTEGER NOT NULL,"
                + "FOREIGN KEY(farmer_id) REFERENCES " + T_FARMERS + "(id) ON DELETE CASCADE)");

        db.execSQL("CREATE TABLE " + T_FINANCE + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "farmer_id INTEGER NOT NULL,"
                + "type TEXT NOT NULL,"
                + "category TEXT NOT NULL,"
                + "title TEXT NOT NULL,"
                + "amount REAL NOT NULL,"
                + "entry_date TEXT NOT NULL,"
                + "notes TEXT,"
                + "FOREIGN KEY(farmer_id) REFERENCES " + T_FARMERS + "(id) ON DELETE CASCADE)");

        db.execSQL("CREATE TABLE " + T_REMINDERS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "farmer_id INTEGER NOT NULL,"
                + "title TEXT NOT NULL,"
                + "category TEXT NOT NULL,"
                + "due_timestamp INTEGER NOT NULL,"
                + "completed INTEGER NOT NULL DEFAULT 0,"
                + "notes TEXT,"
                + "FOREIGN KEY(farmer_id) REFERENCES " + T_FARMERS + "(id) ON DELETE CASCADE)");

        db.execSQL("CREATE TABLE " + T_ALERTS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "firestore_id TEXT,"
                + "reporter_uid TEXT,"
                + "state TEXT NOT NULL,"
                + "district TEXT NOT NULL,"
                + "crop_name TEXT NOT NULL,"
                + "disease_name TEXT NOT NULL,"
                + "severity TEXT NOT NULL,"
                + "affected_area TEXT,"
                + "description TEXT,"
                + "latitude REAL,"
                + "longitude REAL,"
                + "photo_path TEXT,"
                + "photo_thumbnail_b64 TEXT,"
                + "symptoms TEXT,"
                + "preventive_measures TEXT,"
                + "reported_at INTEGER NOT NULL,"
                + "reported_by_phone TEXT,"
                + "status TEXT NOT NULL DEFAULT 'PENDING',"
                + "verified_by TEXT,"
                + "verified_at INTEGER DEFAULT 0,"
                + "admin_note TEXT,"
                + "synced_to_cloud INTEGER NOT NULL DEFAULT 0)");

        db.execSQL("CREATE TABLE " + T_SCANS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "farmer_id INTEGER NOT NULL,"
                + "predicted_label TEXT NOT NULL,"
                + "crop_name TEXT NOT NULL,"
                + "condition_name TEXT NOT NULL,"
                + "confidence REAL NOT NULL,"
                + "top_predictions TEXT,"
                + "advice TEXT,"
                + "image_path TEXT,"
                + "scanned_at INTEGER NOT NULL,"
                + "FOREIGN KEY(farmer_id) REFERENCES " + T_FARMERS + "(id) ON DELETE CASCADE)");

        db.execSQL("CREATE TABLE " + T_MARKET + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "seller_farmer_id INTEGER NOT NULL,"
                + "seller_name TEXT NOT NULL,"
                + "seller_phone TEXT NOT NULL,"
                + "title TEXT NOT NULL,"
                + "category TEXT NOT NULL,"
                + "price_inr REAL NOT NULL,"
                + "unit TEXT NOT NULL,"
                + "state TEXT NOT NULL,"
                + "district TEXT NOT NULL,"
                + "description TEXT,"
                + "created_at INTEGER NOT NULL,"
                + "status TEXT NOT NULL DEFAULT 'ACTIVE',"
                + "FOREIGN KEY(seller_farmer_id) REFERENCES " + T_FARMERS + "(id) ON DELETE CASCADE)");

        db.execSQL("CREATE TABLE " + T_IRRIGATION + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "farmer_id INTEGER NOT NULL,"
                + "crop_name TEXT NOT NULL,"
                + "soil_type TEXT NOT NULL,"
                + "area_acres REAL NOT NULL,"
                + "water_liters_per_cycle REAL NOT NULL,"
                + "interval_days INTEGER NOT NULL,"
                + "recommended_method TEXT NOT NULL,"
                + "created_at INTEGER NOT NULL,"
                + "FOREIGN KEY(farmer_id) REFERENCES " + T_FARMERS + "(id) ON DELETE CASCADE)");

        db.execSQL("CREATE TABLE " + T_ADMIN + " ("
                + "id INTEGER PRIMARY KEY CHECK (id = 1),"
                + "username TEXT NOT NULL,"
                + "password_salt TEXT NOT NULL,"
                + "password_hash TEXT NOT NULL,"
                + "updated_at INTEGER NOT NULL)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            safeAddColumn(db, T_ALERTS, "firestore_id", "TEXT");
            safeAddColumn(db, T_ALERTS, "reporter_uid", "TEXT");
            safeAddColumn(db, T_ALERTS, "affected_area", "TEXT");
            safeAddColumn(db, T_ALERTS, "latitude", "REAL");
            safeAddColumn(db, T_ALERTS, "longitude", "REAL");
            safeAddColumn(db, T_ALERTS, "photo_path", "TEXT");
            safeAddColumn(db, T_ALERTS, "photo_thumbnail_b64", "TEXT");
            safeAddColumn(db, T_ALERTS, "symptoms", "TEXT");
            safeAddColumn(db, T_ALERTS, "preventive_measures", "TEXT");
            safeAddColumn(db, T_ALERTS, "verified_by", "TEXT");
            safeAddColumn(db, T_ALERTS, "verified_at", "INTEGER DEFAULT 0");
            safeAddColumn(db, T_ALERTS, "admin_note", "TEXT");
            safeAddColumn(db, T_ALERTS, "synced_to_cloud", "INTEGER NOT NULL DEFAULT 0");
            // Existing unverified farmer rows must not remain marked ACTIVE without verification.
            db.execSQL("UPDATE " + T_ALERTS + " SET status = 'PENDING' WHERE status = 'ACTIVE'");
        }
    }

    private void safeAddColumn(SQLiteDatabase db, String table, String column, String definition) {
        try {
            db.execSQL("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
        } catch (Exception ignored) {
            // Column already exists
        }
    }
}
