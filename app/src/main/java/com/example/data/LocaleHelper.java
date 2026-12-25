package com.example.data;

import android.content.Context;
import android.content.res.Configuration;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import com.example.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Locale;

public final class LocaleHelper {
    public static final String[] LANGUAGE_CODES = {"en", "te", "hi", "ta", "kn"};
    public static final String[] LANGUAGE_LABELS = {
            "English",
            "తెలుగు (Telugu)",
            "हिन्दी (Hindi)",
            "தமிழ் (Tamil)",
            "ಕನ್ನಡ (Kannada)"
    };

    private LocaleHelper() {
    }

    public static String normalizeCode(String code) {
        if (code == null) return "en";
        String c = code.trim().toLowerCase(Locale.ROOT);
        if (c.startsWith("te")) return "te";
        if (c.startsWith("hi")) return "hi";
        if (c.startsWith("ta")) return "ta";
        if (c.startsWith("kn")) return "kn";
        return "en";
    }

    public static String codeFromLabel(String label) {
        if (label == null) {
            return "en";
        }
        String trimmed = label.trim();
        for (int i = 0; i < LANGUAGE_LABELS.length; i++) {
            if (LANGUAGE_LABELS[i].equalsIgnoreCase(trimmed)
                    || LANGUAGE_CODES[i].equalsIgnoreCase(trimmed)) {
                return LANGUAGE_CODES[i];
            }
        }
        if (trimmed.toLowerCase(Locale.ROOT).contains("telugu")) return "te";
        if (trimmed.toLowerCase(Locale.ROOT).contains("hindi")) return "hi";
        if (trimmed.toLowerCase(Locale.ROOT).contains("tamil")) return "ta";
        if (trimmed.toLowerCase(Locale.ROOT).contains("kannada")) return "kn";
        return "en";
    }

    public static String labelFromCode(String code) {
        String normalized = normalizeCode(code);
        for (int i = 0; i < LANGUAGE_CODES.length; i++) {
            if (LANGUAGE_CODES[i].equals(normalized)) {
                return LANGUAGE_LABELS[i];
            }
        }
        return LANGUAGE_LABELS[0];
    }

    public static void applyLanguage(String languageCode) {
        String code = normalizeCode(languageCode);
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code));
    }

    /**
     * Returns a Context configured with the farmer's selected locale so background
     * receivers (like ReminderReceiver notifications) display translated strings.
     */
    public static Context getLocalizedContext(Context context, String languageCode) {
        String code = normalizeCode(languageCode);
        Locale locale = new Locale(code);
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.setLocale(locale);
        return context.createConfigurationContext(config);
    }

    public static void showLanguagePickerDialog(AppCompatActivity activity,
                                                SessionManager session,
                                                KisaanRepository repo,
                                                long farmerId) {
        int currentIdx = 0;
        String activeCode = normalizeCode(session.getLanguageCode());
        for (int i = 0; i < LANGUAGE_CODES.length; i++) {
            if (LANGUAGE_CODES[i].equals(activeCode)) {
                currentIdx = i;
                break;
            }
        }
        new MaterialAlertDialogBuilder(activity, R.style.Widget_Kisaan_Dialog)
                .setTitle(R.string.label_select_language)
                .setSingleChoiceItems(LANGUAGE_LABELS, currentIdx, (dialog, which) -> {
                    String newCode = LANGUAGE_CODES[which];
                    session.setLanguageCode(newCode);
                    if (repo != null && farmerId > 0L) {
                        repo.updateFarmerLanguage(farmerId, newCode);
                    }
                    dialog.dismiss();
                    applyLanguage(newCode);
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }
}
