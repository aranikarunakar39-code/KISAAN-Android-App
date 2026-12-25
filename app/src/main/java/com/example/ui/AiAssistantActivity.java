package com.example.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.R;
import com.example.data.KisaanRepository;
import com.example.data.SessionManager;
import com.example.databinding.ActivityAiAssistantBinding;
import com.example.firebase.AppCheckHelper;
import com.example.firebase.FirebaseAiRepository;
import com.example.model.CropItem;
import com.example.model.Farmer;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class AiAssistantActivity extends AppCompatActivity {
    private static final String TAG = "AiAssistantActivity";
    static final String PREFS_CHAT_HISTORY = "kisaan_ai_chat";
    private static final String KEY_HISTORY_PREFIX = "history_";
    private static final int MAX_SAVED_MESSAGES = 40;

    static final class StoredMessage {
        final boolean fromUser;
        final String text;
        final boolean isError;

        StoredMessage(boolean fromUser, String text, boolean isError) {
            this.fromUser = fromUser;
            this.text = text;
            this.isError = isError;
        }
    }

    private ActivityAiAssistantBinding binding;
    private FirebaseAiRepository aiRepository;
    private Farmer currentFarmer;
    private long farmerId = -1L;
    private String cropContext = "";
    private TextView pendingBubble;
    private boolean requestInFlight = false;
    private final List<StoredMessage> savedMessages = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AppCheckHelper.configureAppCheck(this, getIntent());
        binding = ActivityAiAssistantBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.enable(this, binding.getRoot(), binding.toolbar, null);

        // Live Gemini AI powered by Firebase AI Logic + App Check (no API key or sample fallback)
        aiRepository = new FirebaseAiRepository();
        SessionManager session = new SessionManager(this);
        farmerId = session.getFarmerId();
        KisaanRepository repo = new KisaanRepository(this);
        currentFarmer = repo.findFarmerById(farmerId);
        if (currentFarmer != null) {
            List<CropItem> crops = repo.getCropsForFarmer(currentFarmer.id);
            if (!crops.isEmpty()) {
                cropContext = crops.get(0).name;
            }
        }

        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_clear_chat) {
                confirmClearChat();
                return true;
            }
            return false;
        });

        binding.btnSendChat.setOnClickListener(v -> sendMessage(binding.etChatInput.getText().toString()));
        binding.etChatInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendMessage(binding.etChatInput.getText().toString());
                return true;
            }
            return false;
        });

        binding.chipPromptFert.setOnClickListener(v -> sendMessage(getString(R.string.ai_chip_fertilizer)));
        binding.chipPromptWater.setOnClickListener(v -> sendMessage(getString(R.string.ai_chip_watering)));
        binding.chipPromptDisease.setOnClickListener(v -> sendMessage(getString(R.string.ai_chip_spots)));
        binding.chipPromptSpray.setOnClickListener(v -> sendMessage(getString(R.string.ai_chip_spray)));

        restoreConversation();
    }

    private void restoreConversation() {
        binding.containerMessages.removeAllViews();
        savedMessages.clear();
        savedMessages.addAll(loadChatHistory(this, farmerId));

        if (savedMessages.isEmpty()) {
            addBubble(false, false, getString(R.string.greeting_prefix) + "!\n\n" + getString(R.string.ai_greeting_live));
            aiRepository.clearHistory();
            return;
        }

        List<FirebaseAiRepository.ChatTurn> turns = new ArrayList<>();
        for (StoredMessage msg : savedMessages) {
            addBubble(msg.fromUser, msg.isError, msg.text);
            if (!msg.isError) {
                turns.add(new FirebaseAiRepository.ChatTurn(msg.fromUser, msg.text));
            }
        }
        aiRepository.restoreHistory(turns);
        scrollToBottom();
    }

    private void confirmClearChat() {
        if (requestInFlight) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.ai_clear_chat)
                .setMessage(R.string.ai_confirm_clear_msg)
                .setNegativeButton(R.string.ai_action_cancel, null)
                .setPositiveButton(R.string.ai_action_clear, (d, which) -> {
                    clearChatHistory(this, farmerId);
                    aiRepository.clearHistory();
                    savedMessages.clear();
                    pendingBubble = null;
                    binding.containerMessages.removeAllViews();
                    addBubble(false, false, getString(R.string.greeting_prefix) + "!\n\n" + getString(R.string.ai_greeting_live));
                })
                .show();
    }

    private void setRequestInFlight(boolean inFlight) {
        requestInFlight = inFlight;
        binding.btnSendChat.setEnabled(!inFlight);
        binding.chipPromptFert.setEnabled(!inFlight);
        binding.chipPromptWater.setEnabled(!inFlight);
        binding.chipPromptDisease.setEnabled(!inFlight);
        binding.chipPromptSpray.setEnabled(!inFlight);
        binding.progressAiLoading.setVisibility(inFlight ? View.VISIBLE : View.GONE);
    }

    private void sendMessage(String raw) {
        if (requestInFlight) return;
        final String text = raw != null ? raw.trim() : "";
        if (text.isEmpty()) return;

        binding.etChatInput.setText("");
        setRequestInFlight(true);
        addBubble(true, false, text);
        pendingBubble = addBubble(false, false, getString(R.string.ai_thinking));

        String loc = currentFarmer != null ? (currentFarmer.district + ", " + currentFarmer.state) : "";
        String lang = new SessionManager(this).getLanguageCode();

        aiRepository.sendMessageStream(text, cropContext, loc, lang, new FirebaseAiRepository.StreamCallback() {
            @Override
            public void onChunk(String accumulatedText) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (pendingBubble != null) {
                        pendingBubble.setText(accumulatedText);
                        scrollToBottom();
                    }
                });
            }

            @Override
            public void onComplete(String fullText) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (pendingBubble != null) {
                        pendingBubble.setText(fullText);
                        styleBubble(pendingBubble, false, false);
                        pendingBubble = null;
                    } else {
                        addBubble(false, false, fullText);
                    }
                    savedMessages.add(new StoredMessage(true, text, false));
                    savedMessages.add(new StoredMessage(false, fullText, false));
                    saveChatHistory(AiAssistantActivity.this, farmerId, savedMessages);
                    setRequestInFlight(false);
                    scrollToBottom();
                });
            }

            @Override
            public void onError(FirebaseAiRepository.ErrorKind kind, String technicalDetail) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    String errorMsg = localizedErrorMessage(kind, technicalDetail);
                    if (pendingBubble != null) {
                        pendingBubble.setText(errorMsg);
                        styleBubble(pendingBubble, false, true);
                        pendingBubble = null;
                    } else {
                        addBubble(false, true, errorMsg);
                    }
                    savedMessages.add(new StoredMessage(true, text, false));
                    savedMessages.add(new StoredMessage(false, errorMsg, true));
                    saveChatHistory(AiAssistantActivity.this, farmerId, savedMessages);
                    setRequestInFlight(false);
                    scrollToBottom();
                });
            }
        });
    }

    private String localizedErrorMessage(FirebaseAiRepository.ErrorKind kind, String technicalDetail) {
        switch (kind) {
            case NO_INTERNET:
                return getString(R.string.ai_err_no_internet);
            case TIMEOUT:
                return getString(R.string.ai_err_timeout);
            case BUSY_QUOTA:
                return getString(R.string.ai_err_busy);
            case APP_CHECK:
                return getString(R.string.ai_err_app_check);
            case BLOCKED:
                return getString(R.string.ai_err_blocked);
            case EMPTY:
                return getString(R.string.ai_err_empty);
            case SERVICE_ERROR:
            default:
                String detail = technicalDetail != null && !technicalDetail.trim().isEmpty()
                        ? technicalDetail.trim()
                        : getString(R.string.mod_ai_assistant);
                return getString(R.string.ai_err_service, detail);
        }
    }

    private TextView addBubble(boolean fromUser, boolean isError, String text) {
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        wrapper.setGravity(fromUser ? Gravity.END : Gravity.START);
        wrapper.setPadding(0, dp(4), 0, dp(6));

        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(14f);
        tv.setLineSpacing(dp(3), 1f);
        tv.setMaxWidth(Math.round(getResources().getDisplayMetrics().widthPixels * 0.80f));
        tv.setPadding(dp(14), dp(10), dp(14), dp(10));
        styleBubble(tv, fromUser, isError);

        wrapper.addView(tv);
        binding.containerMessages.addView(wrapper);
        scrollToBottom();
        return tv;
    }

    private void styleBubble(TextView tv, boolean fromUser, boolean isError) {
        if (fromUser) {
            tv.setBackgroundResource(R.drawable.bg_chat_user);
            tv.setTextColor(ContextCompat.getColor(this, R.color.white));
        } else if (isError) {
            tv.setBackgroundResource(R.drawable.bg_chat_error);
            tv.setTextColor(ContextCompat.getColor(this, R.color.coral_danger));
        } else {
            tv.setBackgroundResource(R.drawable.bg_chat_assistant);
            tv.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        }
    }

    private void scrollToBottom() {
        binding.scrollChat.post(() -> binding.scrollChat.fullScroll(View.FOCUS_DOWN));
    }

    static List<StoredMessage> loadChatHistory(Context context, long farmerId) {
        List<StoredMessage> result = new ArrayList<>();
        SharedPreferences prefs = context.getSharedPreferences(PREFS_CHAT_HISTORY, Context.MODE_PRIVATE);
        String raw = prefs.getString(KEY_HISTORY_PREFIX + farmerId, null);
        if (raw == null || raw.trim().isEmpty()) {
            return result;
        }
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj == null) continue;
                String text = obj.optString("text", "");
                if (text.trim().isEmpty()) continue;
                boolean fromUser = "user".equals(obj.optString("role", "model"));
                boolean isError = obj.optBoolean("error", false);
                result.add(new StoredMessage(fromUser, text, isError));
            }
        } catch (Exception e) {
            Log.w(TAG, "Failed to parse saved chat history", e);
        }
        return result;
    }

    static void saveChatHistory(Context context, long farmerId, List<StoredMessage> messages) {
        int start = Math.max(0, messages.size() - MAX_SAVED_MESSAGES);
        JSONArray arr = new JSONArray();
        try {
            for (int i = start; i < messages.size(); i++) {
                StoredMessage msg = messages.get(i);
                JSONObject obj = new JSONObject();
                obj.put("role", msg.fromUser ? "user" : "model");
                obj.put("text", msg.text);
                obj.put("error", msg.isError);
                arr.put(obj);
            }
            SharedPreferences prefs = context.getSharedPreferences(PREFS_CHAT_HISTORY, Context.MODE_PRIVATE);
            prefs.edit().putString(KEY_HISTORY_PREFIX + farmerId, arr.toString()).apply();
        } catch (Exception e) {
            Log.w(TAG, "Failed to save chat history", e);
        }
    }

    static void clearChatHistory(Context context, long farmerId) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_CHAT_HISTORY, Context.MODE_PRIVATE);
        prefs.edit().remove(KEY_HISTORY_PREFIX + farmerId).apply();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        if (aiRepository != null) {
            aiRepository.shutdown();
        }
        super.onDestroy();
    }
}
