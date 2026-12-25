package com.example.data;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.example.R;

public class ReminderReceiver extends BroadcastReceiver {
    public static final String CHANNEL_ID = "kisaan_reminders";
    public static final String EXTRA_TITLE = "extra_title";
    public static final String EXTRA_CATEGORY = "extra_category";
    public static final String EXTRA_ID = "extra_id";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        Context locCtx = LocaleHelper.getLocalizedContext(context, new SessionManager(context).getLanguageCode());
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                locCtx.getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription(locCtx.getString(R.string.notif_channel_desc));
        nm.createNotificationChannel(channel);

        String title = intent.getStringExtra(EXTRA_TITLE);
        String category = intent.getStringExtra(EXTRA_CATEGORY);
        String lang = new SessionManager(context).getLanguageCode();
        String localizedCategory = category != null
                ? DynamicTranslator.translateTerm(category, lang)
                : locCtx.getString(R.string.notif_default_text);
        int id = (int) (intent.getLongExtra(EXTRA_ID, System.currentTimeMillis()) & 0x7FFFFFFF);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(locCtx, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_bell)
                .setContentTitle(title != null ? title : locCtx.getString(R.string.app_name))
                .setContentText(localizedCategory)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true);

        nm.notify(id, builder.build());
    }
}
