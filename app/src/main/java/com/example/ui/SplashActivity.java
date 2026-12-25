package com.example.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AppCompatActivity;

import com.example.MainActivity;
import com.example.R;
import com.example.data.KisaanRepository;
import com.example.data.LocaleHelper;
import com.example.data.SessionManager;
import com.example.firebase.AppCheckHelper;

public class SplashActivity extends AppCompatActivity {
    private static final long SPLASH_DELAY_MS = 900L;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable routeTask;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SessionManager session = new SessionManager(this);
        session.applySavedTheme();
        LocaleHelper.applyLanguage(session.getLanguageCode());
        super.onCreate(savedInstanceState);
        // Capture FIREBASE_APPCHECK_DEBUG_TOKEN on the launcher activity before navigating away.
        AppCheckHelper.configureAppCheck(this, getIntent());
        setContentView(R.layout.activity_splash);
        EdgeToEdgeHelper.enable(this, findViewById(R.id.rootSplash));

        KisaanRepository repo = new KisaanRepository(this);
        routeTask = () -> {
            Intent target;
            if (session.isFarmerLoggedIn() && repo.findFarmerById(session.getFarmerId()) != null) {
                target = new Intent(this, MainActivity.class);
            } else {
                if (session.isFarmerLoggedIn()) {
                    session.logoutFarmer();
                }
                target = new Intent(this, WelcomeActivity.class);
            }
            AppCheckHelper.forwardDebugTokenExtra(getIntent(), target);
            startActivity(target);
            finish();
        };
        handler.postDelayed(routeTask, SPLASH_DELAY_MS);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        AppCheckHelper.configureAppCheck(this, intent);
    }

    @Override
    protected void onDestroy() {
        if (routeTask != null) {
            handler.removeCallbacks(routeTask);
        }
        super.onDestroy();
    }
}
