package com.example.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;

import com.example.R;
import com.example.data.KisaanDbHelper;
import com.example.data.KisaanRepository;
import com.example.data.SessionManager;
import com.example.firebase.FirebaseAiRepository;
import com.example.firebase.FirebaseAiRepository.ChatTurn;
import com.example.firebase.FirebaseAiRepository.ErrorKind;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeoutException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {36})
public class AiHelperTest {
    private Context context;
    private KisaanRepository repo;
    private SessionManager session;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        KisaanDbHelper.getInstance(context).close();
        context.deleteDatabase(KisaanDbHelper.DB_NAME);
        context.getSharedPreferences(AiAssistantActivity.PREFS_CHAT_HISTORY, Context.MODE_PRIVATE)
                .edit().clear().commit();
        repo = new KisaanRepository(context);
        session = new SessionManager(context);
    }

    @Test
    public void testAiAssistantInflatesLiveWithoutSampleMode() {
        long fid = repo.registerFarmer("Ravi", "9876501234", "Telangana", "Warangal", "en");
        session.saveFarmerSession(fid, "9876501234", "en");

        AiAssistantActivity act = Robolectric.buildActivity(AiAssistantActivity.class).setup().get();
        View loading = act.findViewById(R.id.progressAiLoading);
        assertNotNull(loading);
        assertEquals(View.GONE, loading.getVisibility());
        assertNotNull(act.findViewById(R.id.btnSendChat));
        assertNotNull(act.findViewById(R.id.tvAiLiveBanner));

        String visibleText = collectAllText(act.getWindow().getDecorView()).toLowerCase();
        assertFalse("AI Helper must NOT show Sample Mode text", visibleText.contains("sample mode"));
        assertFalse("AI Helper must NOT show sample farming responses text",
                visibleText.contains("sample farming responses"));
        assertTrue("AI Helper must show live Gemini notice", visibleText.contains("gemini ai"));
    }

    @Test
    public void testChatHistoryPersistenceAndClear() {
        long fid = 42L;
        List<AiAssistantActivity.StoredMessage> messages = Arrays.asList(
                new AiAssistantActivity.StoredMessage(true, "Yellow spots on tomato leaves?", false),
                new AiAssistantActivity.StoredMessage(false, "Check for early blight and improve airflow.", false),
                new AiAssistantActivity.StoredMessage(true, "Next question offline", false),
                new AiAssistantActivity.StoredMessage(false, "No internet connection.", true)
        );
        AiAssistantActivity.saveChatHistory(context, fid, messages);

        List<AiAssistantActivity.StoredMessage> loaded = AiAssistantActivity.loadChatHistory(context, fid);
        assertEquals(4, loaded.size());
        assertTrue(loaded.get(0).fromUser);
        assertFalse(loaded.get(1).isError);
        assertTrue(loaded.get(3).isError);

        AiAssistantActivity.clearChatHistory(context, fid);
        assertTrue(AiAssistantActivity.loadChatHistory(context, fid).isEmpty());
    }

    @Test
    public void testErrorClassificationAndTransientFailoverRules() {
        assertEquals(ErrorKind.NO_INTERNET,
                FirebaseAiRepository.classifyError(new UnknownHostException("Unable to resolve host")));
        assertEquals(ErrorKind.NO_INTERNET,
                FirebaseAiRepository.classifyError(new ConnectException("Failed to connect")));
        assertEquals(ErrorKind.TIMEOUT,
                FirebaseAiRepository.classifyError(new TimeoutException("timed out")));
        assertEquals(ErrorKind.TIMEOUT,
                FirebaseAiRepository.classifyError(new SocketTimeoutException("Read timed out")));
        assertEquals(ErrorKind.APP_CHECK,
                FirebaseAiRepository.classifyError(new RuntimeException("HTTP 403 App Check token rejected")));
        assertEquals(ErrorKind.APP_CHECK,
                FirebaseAiRepository.classifyError(new RuntimeException("401 Unauthorized")));
        assertEquals(ErrorKind.BUSY_QUOTA,
                FirebaseAiRepository.classifyError(new RuntimeException("HTTP 429 Resource exhausted")));
        assertEquals(ErrorKind.BUSY_QUOTA,
                FirebaseAiRepository.classifyError(new RuntimeException("503 Service unavailable")));
        assertEquals(ErrorKind.SERVICE_ERROR,
                FirebaseAiRepository.classifyError(new RuntimeException("HTTP 400 Invalid argument")));

        assertFalse("Must never fail over on App Check 403",
                FirebaseAiRepository.isTransientFailure(new RuntimeException("HTTP 403 App Check failed")));
        assertFalse("Must never fail over on HTTP 400",
                FirebaseAiRepository.isTransientFailure(new RuntimeException("HTTP 400 Invalid argument")));
        assertFalse("Must never fail over on no internet",
                FirebaseAiRepository.isTransientFailure(new UnknownHostException("offline")));
        assertTrue("Must fail over on timeout",
                FirebaseAiRepository.isTransientFailure(new TimeoutException("timeout")));
    }

    @Test
    public void testHistoryNormalizationAndPromptFormatting() {
        FirebaseAiRepository ai = new FirebaseAiRepository();
        try {
            // Leading model turn and trailing dangling user turn must be dropped.
            ai.restoreHistory(Arrays.asList(
                    new ChatTurn(false, "Welcome"),
                    new ChatTurn(true, "How to water rice?"),
                    new ChatTurn(false, "Keep 2-5 cm standing water during active tillering."),
                    new ChatTurn(true, "Dangling failed message")
            ));
            assertEquals(2, ai.getHistorySize());

            ai.clearHistory();
            assertEquals(0, ai.getHistorySize());
        } finally {
            ai.shutdown();
        }

        assertEquals("Telugu", FirebaseAiRepository.languageNameForPrompt("te"));
        assertEquals("Hindi", FirebaseAiRepository.languageNameForPrompt("hi"));
        assertEquals("Tamil", FirebaseAiRepository.languageNameForPrompt("ta"));
        assertEquals("Kannada", FirebaseAiRepository.languageNameForPrompt("kn"));
        assertEquals("English", FirebaseAiRepository.languageNameForPrompt("en"));

        String prompt = FirebaseAiRepository.buildPrompt("Leaf curl?", "Chilli", "Guntur, Andhra Pradesh", "Telugu");
        assertTrue(prompt.contains("Respond clearly in Telugu."));
        assertTrue(prompt.contains("Farmer's crop: Chilli"));
        assertTrue(prompt.contains("Location: Guntur, Andhra Pradesh"));
        assertTrue(prompt.contains("Question: Leaf curl?"));
    }

    @Test
    public void testSplashCapturesAndForwardsAppCheckDebugToken() {
        String fakeToken = "00000000-1111-2222-3333-444444444444";
        android.content.Intent launch = new android.content.Intent(context, SplashActivity.class);
        launch.putExtra(com.example.firebase.AppCheckHelper.DEBUG_TOKEN_EXTRA, fakeToken);

        SplashActivity splash = Robolectric.buildActivity(SplashActivity.class, launch).create().get();
        assertNotNull(splash);

        android.content.Intent forwarded = new android.content.Intent();
        com.example.firebase.AppCheckHelper.forwardDebugTokenExtra(splash.getIntent(), forwarded);
        assertEquals(fakeToken,
                forwarded.getStringExtra(com.example.firebase.AppCheckHelper.DEBUG_TOKEN_EXTRA));

        // Verify persistence store received the token synchronously when FirebaseApp is initialized.
        if (!com.google.firebase.FirebaseApp.getApps(context).isEmpty()) {
            String key = com.google.firebase.FirebaseApp.getInstance().getPersistenceKey();
            android.content.SharedPreferences prefs = context.getSharedPreferences(
                    "com.google.firebase.appcheck.debug.store." + key,
                    Context.MODE_PRIVATE
            );
            assertEquals(fakeToken,
                    prefs.getString("com.google.firebase.appcheck.debug.DEBUG_SECRET", null));
        }
    }

    private String collectAllText(View v) {
        StringBuilder sb = new StringBuilder();
        if (v instanceof TextView) {
            sb.append(((TextView) v).getText()).append(" ");
        } else if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                sb.append(collectAllText(vg.getChildAt(i)));
            }
        }
        return sb.toString();
    }
}
