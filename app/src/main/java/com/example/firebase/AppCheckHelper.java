package com.example.firebase;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;

import com.example.BuildConfig;
import com.google.firebase.FirebaseApp;
import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory;
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory;

/**
 * Configures Firebase App Check before any Firebase AI Logic calls.
 * Debug builds read FIREBASE_APPCHECK_DEBUG_TOKEN from launch Intent extras
 * and commit() it synchronously; release builds use reCAPTCHA Enterprise.
 */
public final class AppCheckHelper {
    private static final String TAG = "AppCheckInit";
    public static final String DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN";
    private static final String DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store.";
    private static final String DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET";
    private static final String RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key";

    private static volatile boolean providerInstalled = false;
    private static volatile String lastDebugToken = null;

    private AppCheckHelper() {
    }

    public static void forwardDebugTokenExtra(Intent source, Intent target) {
        if (source == null || target == null) return;
        String token = source.getStringExtra(DEBUG_TOKEN_EXTRA);
        if (token != null && !token.isEmpty()) {
            target.putExtra(DEBUG_TOKEN_EXTRA, token);
        }
    }

    public static void configureAppCheck(Context context, Intent intent) {
        try {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context);
            }

            if (BuildConfig.DEBUG) {
                String debugToken = intent != null ? intent.getStringExtra(DEBUG_TOKEN_EXTRA) : null;
                boolean tokenUpdated = false;
                if (debugToken != null && !debugToken.isEmpty()) {
                    String persistenceKey = FirebaseApp.getInstance().getPersistenceKey();
                    SharedPreferences prefs = context.getSharedPreferences(
                            DEBUG_STORE_PREFIX + persistenceKey,
                            Context.MODE_PRIVATE
                    );
                    // CRITICAL: synchronous commit() so DebugAppCheckProviderFactory sees the secret immediately.
                    prefs.edit()
                            .putString(DEBUG_SECRET_KEY, debugToken)
                            .commit();
                    tokenUpdated = !debugToken.equals(lastDebugToken);
                    lastDebugToken = debugToken;
                    Log.d(TAG, "App Check debug secret configured successfully.");
                } else if (!providerInstalled) {
                    Log.w(TAG, "No debug token found in Intent extra.");
                }

                if (!providerInstalled || tokenUpdated) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                            DebugAppCheckProviderFactory.getInstance()
                    );
                    providerInstalled = true;
                    Log.d(TAG, "DebugAppCheckProviderFactory installed.");
                }
            } else if (!providerInstalled) {
                int resId = context.getResources().getIdentifier(
                        RECAPTCHA_SITE_KEY_RES, "string", context.getPackageName());
                if (resId != 0) {
                    String siteKey = context.getString(resId);
                    if (siteKey != null && !siteKey.trim().isEmpty()) {
                        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                                RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                        );
                        providerInstalled = true;
                        Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.");
                    } else {
                        Log.e(TAG, "recaptcha_site_key resource string is blank.");
                    }
                } else {
                    Log.e(TAG, "recaptcha_site_key string resource not found in package.");
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to initialize Firebase App Check", e);
        }
    }
}
