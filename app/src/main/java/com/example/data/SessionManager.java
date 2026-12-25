package com.example.data;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

public final class SessionManager {
    private static final String PREFS_NAME = "kisaan_session_prefs";
    private static final String KEY_FARMER_ID = "farmer_id";
    private static final String KEY_FARMER_PHONE = "farmer_phone";
    private static final String KEY_LANG_CODE = "lang_code";
    private static final String KEY_THEME_MODE = "theme_mode"; // system | light | dark
    private static final String KEY_NOTIFICATIONS_ENABLED = "notifications_enabled";
    private static final String KEY_WEATHER_AUTO_REFRESH = "weather_auto_refresh";

    public static final String THEME_SYSTEM = "system";
    public static final String THEME_LIGHT = "light";
    public static final String THEME_DARK = "dark";

    // Transient in-memory admin session token (never persisted to SharedPreferences)
    private static volatile String activeAdminToken = null;
    private static volatile String activeAdminUsername = null;

    private final SharedPreferences prefs;

    public SessionManager(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public void saveFarmerSession(long farmerId, String phone, String languageCode) {
        prefs.edit()
                .putLong(KEY_FARMER_ID, farmerId)
                .putString(KEY_FARMER_PHONE, phone)
                .putString(KEY_LANG_CODE, languageCode != null ? languageCode : "en")
                .apply();
    }

    public long getFarmerId() {
        return prefs.getLong(KEY_FARMER_ID, -1L);
    }

    public String getFarmerPhone() {
        return prefs.getString(KEY_FARMER_PHONE, "");
    }

    public boolean isFarmerLoggedIn() {
        return getFarmerId() > 0L;
    }

    public void logoutFarmer() {
        prefs.edit()
                .remove(KEY_FARMER_ID)
                .remove(KEY_FARMER_PHONE)
                .apply();
    }

    public void setLanguageCode(String code) {
        prefs.edit().putString(KEY_LANG_CODE, code != null ? code : "en").apply();
    }

    public String getLanguageCode() {
        return prefs.getString(KEY_LANG_CODE, "en");
    }

    public void setThemeMode(String mode) {
        String clean = THEME_LIGHT.equals(mode) || THEME_DARK.equals(mode) ? mode : THEME_SYSTEM;
        prefs.edit().putString(KEY_THEME_MODE, clean).apply();
        applyThemeMode(clean);
    }

    public String getThemeMode() {
        return prefs.getString(KEY_THEME_MODE, THEME_SYSTEM);
    }

    public void applySavedTheme() {
        applyThemeMode(getThemeMode());
    }

    public static void applyThemeMode(String mode) {
        if (THEME_LIGHT.equals(mode)) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        } else if (THEME_DARK.equals(mode)) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        }
    }

    public void setNotificationsEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled).apply();
    }

    public boolean isNotificationsEnabled() {
        return prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, true);
    }

    public void setWeatherAutoRefresh(boolean enabled) {
        prefs.edit().putBoolean(KEY_WEATHER_AUTO_REFRESH, enabled).apply();
    }

    public boolean isWeatherAutoRefreshEnabled() {
        return prefs.getBoolean(KEY_WEATHER_AUTO_REFRESH, true);
    }

    public static void startAdminSession(String username) {
        activeAdminToken = SecurityUtils.generateSessionToken();
        activeAdminUsername = username;
    }

    public static boolean isAdminSessionActive() {
        return activeAdminToken != null && !activeAdminToken.isEmpty();
    }

    public static String getActiveAdminUsername() {
        return activeAdminUsername != null ? activeAdminUsername : "";
    }

    public static void endAdminSession() {
        activeAdminToken = null;
        activeAdminUsername = null;
    }
}
