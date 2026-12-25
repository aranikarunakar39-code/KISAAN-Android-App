package com.example.data;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.example.R;
import com.example.model.DiseaseAlert;
import com.example.ui.AlertDetailActivity;

import java.util.HashSet;
import java.util.Set;

/**
 * Fires deduplicated high-priority Android notifications for newly verified
 * HIGH or MODERATE disease alerts near the farmer.
 * Never notifies on unverified/pending submissions.
 */
public final class AlertNotificationHelper {
    public static final String CHANNEL_ID = "kisaan_disease_alerts";
    static final String PREFS_NOTIFIED = "kisaan_notified_alerts";
    private static final String KEY_IDS = "notified_ids";
    public static final double NEARBY_ALERT_RADIUS_KM = 50.0;

    private AlertNotificationHelper() {
    }

    public static boolean isImportantNearbyVerifiedAlert(DiseaseAlert alert,
                                                         String farmerState,
                                                         String farmerDistrict,
                                                         Double farmerLat,
                                                         Double farmerLon) {
        if (alert == null || !alert.isVerified()) return false;
        boolean important = "HIGH".equalsIgnoreCase(alert.severity)
                || "MODERATE".equalsIgnoreCase(alert.severity);
        if (!important) return false;

        if (farmerLat != null && farmerLon != null && alert.hasCoordinates()) {
            Double dist = AlertGeoHelper.distanceKm(farmerLat, farmerLon, alert.latitude, alert.longitude);
            if (dist != null && dist <= NEARBY_ALERT_RADIUS_KM) {
                return true;
            }
        }
        return farmerState != null && farmerDistrict != null
                && farmerState.equalsIgnoreCase(alert.state)
                && farmerDistrict.equalsIgnoreCase(alert.district);
    }

    public static String notificationKeyFor(DiseaseAlert alert) {
        if (alert.firestoreId != null && !alert.firestoreId.trim().isEmpty()) {
            return "fs_" + alert.firestoreId.trim();
        }
        return "local_" + alert.id;
    }

    public static boolean hasBeenNotified(Context context, String key) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NOTIFIED, Context.MODE_PRIVATE);
        Set<String> ids = prefs.getStringSet(KEY_IDS, null);
        return ids != null && ids.contains(key);
    }

    public static void markNotified(Context context, String key) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NOTIFIED, Context.MODE_PRIVATE);
        Set<String> existing = prefs.getStringSet(KEY_IDS, null);
        Set<String> updated = existing != null ? new HashSet<>(existing) : new HashSet<>();
        updated.add(key);
        prefs.edit().putStringSet(KEY_IDS, updated).apply();
    }

    public static boolean notifyIfImportant(Context context,
                                            DiseaseAlert alert,
                                            String farmerState,
                                            String farmerDistrict,
                                            Double farmerLat,
                                            Double farmerLon) {
        SessionManager session = new SessionManager(context);
        if (!session.isNotificationsEnabled()) return false;
        if (!isImportantNearbyVerifiedAlert(alert, farmerState, farmerDistrict, farmerLat, farmerLon)) {
            return false;
        }
        String key = notificationKeyFor(alert);
        if (hasBeenNotified(context, key)) return false;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return false;
        }

        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return false;

        String lang = session.getLanguageCode();
        Context locCtx = LocaleHelper.getLocalizedContext(context, lang);
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                locCtx.getString(R.string.alert_notif_channel_name),
                NotificationManager.IMPORTANCE_HIGH
        );
        channel.setDescription(locCtx.getString(R.string.alert_notif_channel_desc));
        nm.createNotificationChannel(channel);

        Intent openIntent = new Intent(context, AlertDetailActivity.class);
        openIntent.putExtra(AlertDetailActivity.EXTRA_ALERT_ID, alert.id);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int notifId = (key.hashCode() & 0x7FFFFFFF);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                context, notifId, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        String title = locCtx.getString(R.string.alert_notif_title, alert.cropName, alert.diseaseName);
        String body = locCtx.getString(R.string.alert_notif_body, alert.severity, alert.district, alert.state);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(locCtx, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_alert)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true);

        nm.notify(notifId, builder.build());
        markNotified(context, key);
        return true;
    }
}
