package com.example.ui;

import android.Manifest;
import android.app.AlarmManager;
import android.app.DatePickerDialog;
import android.app.PendingIntent;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Paint;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.R;
import com.example.data.KisaanRepository;
import com.example.data.ReminderReceiver;
import com.example.data.SessionManager;
import com.example.databinding.ActivityRemindersBinding;
import com.example.model.ReminderItem;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class RemindersActivity extends AppCompatActivity {
    private ActivityRemindersBinding binding;
    private KisaanRepository repository;
    private long farmerId;

    private final ActivityResultLauncher<String> notifPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (!Boolean.TRUE.equals(granted)) {
                    Toast.makeText(this, getString(R.string.msg_reminder_no_perm), Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityRemindersBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.enable(this, binding.getRoot(), binding.toolbar, null);

        repository = new KisaanRepository(this);
        farmerId = new SessionManager(this).getFarmerId();

        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.fabAddReminder.setOnClickListener(v -> showAddReminderDialog());

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        }

        refreshReminders();
    }

    private void refreshReminders() {
        binding.containerReminders.removeAllViews();
        List<ReminderItem> list = repository.getReminders(farmerId);
        if (list.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.empty_reminders);
            empty.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(20), dp(48), dp(20), dp(48));
            binding.containerReminders.addView(empty);
            return;
        }

        SimpleDateFormat fmt = new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US);
        for (ReminderItem item : list) {
            MaterialCardView card = new MaterialCardView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            card.setLayoutParams(lp);
            card.setRadius(dp(16));
            card.setCardBackgroundColor(ContextCompat.getColor(this, R.color.surface_card));
            card.setStrokeColor(ContextCompat.getColor(this, R.color.mint_divider));
            card.setStrokeWidth(dp(1));

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(6), dp(10), dp(6), dp(10));

            CheckBox cb = new CheckBox(this);
            cb.setMinimumWidth(dp(48));
            cb.setMinimumHeight(dp(48));
            cb.setChecked(item.completed);
            cb.setOnCheckedChangeListener((btn, isChecked) -> {
                repository.setReminderCompleted(item.id, farmerId, isChecked);
                refreshReminders();
            });

            LinearLayout mid = new LinearLayout(this);
            mid.setOrientation(LinearLayout.VERTICAL);
            mid.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView title = new TextView(this);
            title.setText(item.title);
            title.setTextColor(ContextCompat.getColor(this, item.completed ? R.color.text_muted : R.color.text_primary));
            title.setTextSize(14.5f);
            title.setTypeface(null, android.graphics.Typeface.BOLD);
            if (item.completed) {
                title.setPaintFlags(title.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            }

            TextView meta = new TextView(this);
            meta.setText(item.category + " • " + fmt.format(new Date(item.dueTimestamp)));
            meta.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
            meta.setTextSize(12f);

            mid.addView(title);
            mid.addView(meta);

            ImageButton del = new ImageButton(this);
            del.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
            del.setBackgroundColor(0);
            del.setImageResource(R.drawable.ic_delete);
            del.setContentDescription(getString(R.string.btn_delete));
            del.setOnClickListener(v -> {
                repository.deleteReminder(item.id, farmerId);
                refreshReminders();
            });

            row.addView(cb);
            row.addView(mid);
            row.addView(del);
            card.addView(row);
            binding.containerReminders.addView(card);
        }
    }

    private void showAddReminderDialog() {
        Calendar chosen = Calendar.getInstance();
        chosen.add(Calendar.HOUR_OF_DAY, 2);
        chosen.set(Calendar.MINUTE, 0);

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(10), dp(20), dp(4));

        EditText etTitle = new EditText(this);
        etTitle.setHint(getString(R.string.hint_reminder_title));

        String[] cats = {"Irrigation", "Fertilizer", "Pest Spray", "Weeding", "Harvest", "General"};
        AutoCompleteTextView catView = new AutoCompleteTextView(this);
        catView.setHint(getString(R.string.hint_category));
        catView.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, cats));
        catView.setText("Irrigation", false);
        catView.setInputType(0);
        catView.setOnClickListener(v -> catView.showDropDown());

        SimpleDateFormat fmt = new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US);
        TextView tvWhen = new TextView(this);
        tvWhen.setText(getString(R.string.label_reminder_time_tap, fmt.format(chosen.getTime())));
        tvWhen.setPadding(0, dp(12), 0, dp(12));
        tvWhen.setTextColor(ContextCompat.getColor(this, R.color.mint_primary));
        tvWhen.setOnClickListener(v -> new DatePickerDialog(this, (dpView, y, m, d) -> {
            chosen.set(Calendar.YEAR, y);
            chosen.set(Calendar.MONTH, m);
            chosen.set(Calendar.DAY_OF_MONTH, d);
            new TimePickerDialog(this, (tpView, hh, mm) -> {
                chosen.set(Calendar.HOUR_OF_DAY, hh);
                chosen.set(Calendar.MINUTE, mm);
                tvWhen.setText(getString(R.string.label_reminder_time, fmt.format(chosen.getTime())));
            }, chosen.get(Calendar.HOUR_OF_DAY), chosen.get(Calendar.MINUTE), false).show();
        }, chosen.get(Calendar.YEAR), chosen.get(Calendar.MONTH), chosen.get(Calendar.DAY_OF_MONTH)).show());

        form.addView(etTitle);
        form.addView(catView);
        form.addView(tvWhen);

        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.title_schedule_reminder))
                .setView(form)
                .setPositiveButton(R.string.btn_save, (dialog, which) -> {
                    String title = etTitle.getText().toString().trim();
                    String cat = catView.getText().toString().trim();
                    if (title.isEmpty()) {
                        Toast.makeText(this, getString(R.string.err_reminder_title), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    long id = repository.addReminder(farmerId, title, cat.isEmpty() ? "General" : cat,
                            chosen.getTimeInMillis(), "");
                    scheduleAlarm(id, title, cat, chosen.getTimeInMillis());
                    refreshReminders();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void scheduleAlarm(long id, String title, String category, long triggerAtMs) {
        try {
            AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
            if (am == null || triggerAtMs <= System.currentTimeMillis()) return;
            Intent intent = new Intent(this, ReminderReceiver.class);
            intent.putExtra(ReminderReceiver.EXTRA_ID, id);
            intent.putExtra(ReminderReceiver.EXTRA_TITLE, title);
            intent.putExtra(ReminderReceiver.EXTRA_CATEGORY, category);
            PendingIntent pi = PendingIntent.getBroadcast(
                    this, (int) (id & 0x7FFFFFFF), intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi);
        } catch (Exception ignored) {
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
