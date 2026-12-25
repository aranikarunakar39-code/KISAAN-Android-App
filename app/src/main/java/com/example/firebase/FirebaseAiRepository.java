package com.example.firebase;

import android.util.Log;

import com.example.data.AiRepository;
import com.example.data.LocaleHelper;
import com.google.firebase.ai.FirebaseAI;
import com.google.firebase.ai.GenerativeModel;
import com.google.firebase.ai.java.ChatFutures;
import com.google.firebase.ai.java.GenerativeModelFutures;
import com.google.firebase.ai.type.APINotConfiguredException;
import com.google.firebase.ai.type.Content;
import com.google.firebase.ai.type.ContentBlockedException;
import com.google.firebase.ai.type.FirebaseAIException;
import com.google.firebase.ai.type.GenerateContentResponse;
import com.google.firebase.ai.type.GenerationConfig;
import com.google.firebase.ai.type.InvalidAPIKeyException;
import com.google.firebase.ai.type.PermissionMissingException;
import com.google.firebase.ai.type.PromptBlockedException;
import com.google.firebase.ai.type.QuotaExceededException;
import com.google.firebase.ai.type.RequestTimeoutException;
import com.google.firebase.ai.type.ResponseStoppedException;
import com.google.firebase.ai.type.ServerException;
import com.google.firebase.ai.type.ServiceDisabledException;
import com.google.firebase.ai.type.ThinkingConfig;
import com.google.firebase.ai.type.ThinkingLevel;

import org.reactivestreams.Publisher;
import org.reactivestreams.Subscriber;
import org.reactivestreams.Subscription;

import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;

/**
 * Live Gemini AI Farming Assistant backed by Firebase AI Logic + App Check.
 * Uses multi-turn ChatFutures streaming on gemini-4-hydrogen (ThinkingLevel.LOW)
 * with automatic transient failover to gemini-3.5-flash-lite (ThinkingLevel.MINIMAL)
 * and split 25s / 35s timeouts. No API key or sample fallback is used.
 */
public class FirebaseAiRepository implements AiRepository {
    private static final String TAG = "FirebaseAiRepo";
    private static final String PRIMARY_MODEL = "gemini-4-hydrogen";
    private static final String FALLBACK_MODEL = "gemini-3.5-flash-lite";
    private static final int MAX_OUTPUT_TOKENS = 4096;
    private static final long PRIMARY_TIMEOUT_MS = 25_000L;
    private static final long FALLBACK_TIMEOUT_MS = 35_000L;
    private static final int MAX_HISTORY_TURNS = 40;

    private static final Pattern TRANSIENT_HTTP = Pattern.compile("\\b(?:429|503|504)\\b");
    private static final Pattern NON_TRANSIENT_HTTP = Pattern.compile("\\b(?:400|401|403)\\b");
    private static final String[] TRANSIENT_PHRASES = {
            "unavailable", "overloaded", "high demand",
            "resource exhausted", "resource_exhausted",
            "quota", "rate limit", "too many requests", "deadline exceeded"
    };

    private static final String SYSTEM_INSTRUCTION_TEXT =
            "You are KISAAN AI, an expert, farmer-friendly Indian agronomy assistant. "
                    + "Help farmers clearly with crop diseases, leaf symptom diagnosis, fertilizers and nutrient splits, "
                    + "irrigation scheduling, cultivation practices, pest management, soil health, organic and chemical safety, "
                    + "and weather-appropriate spraying guidance for Indian agriculture. "
                    + "Keep answers practical, concise, easy to scan, and tailored to the farmer's crop and location when provided. "
                    + "Always remind farmers to confirm severe outbreaks or chemical pesticide dosages with a local agronomist "
                    + "or product label. Do NOT discuss Crop Market Prices or Government Schemes. "
                    + "Always respond in the language requested by the user turn (English, Telugu, Hindi, Tamil, or Kannada).";

    public enum ErrorKind {
        NO_INTERNET,
        TIMEOUT,
        BUSY_QUOTA,
        APP_CHECK,
        BLOCKED,
        EMPTY,
        SERVICE_ERROR
    }

    public static final class ChatTurn {
        public final boolean fromUser;
        public final String text;

        public ChatTurn(boolean fromUser, String text) {
            this.fromUser = fromUser;
            this.text = text;
        }
    }

    public interface StreamCallback {
        void onChunk(String accumulatedText);
        void onComplete(String fullText);
        void onError(ErrorKind kind, String technicalDetail);
    }

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Object historyLock = new Object();
    private final List<Content> chatHistory = new ArrayList<>();

    private volatile GenerativeModelFutures primaryModel;
    private volatile GenerativeModelFutures fallbackModel;

    private GenerativeModelFutures getPrimaryModel() {
        if (primaryModel == null) {
            synchronized (this) {
                if (primaryModel == null) {
                    primaryModel = buildModel(PRIMARY_MODEL, ThinkingLevel.LOW);
                }
            }
        }
        return primaryModel;
    }

    private GenerativeModelFutures getFallbackModel() {
        if (fallbackModel == null) {
            synchronized (this) {
                if (fallbackModel == null) {
                    fallbackModel = buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL);
                }
            }
        }
        return fallbackModel;
    }

    private GenerativeModelFutures buildModel(String modelName, ThinkingLevel thinkingLevel) {
        GenerationConfig config = new GenerationConfig.Builder()
                .setThinkingConfig(new ThinkingConfig.Builder()
                        .setThinkingLevel(thinkingLevel)
                        .build())
                .setMaxOutputTokens(MAX_OUTPUT_TOKENS)
                .build();
        Content systemInstruction = new Content.Builder()
                .addText(SYSTEM_INSTRUCTION_TEXT)
                .build();
        GenerativeModel model = FirebaseAI.getInstance().generativeModel(
                modelName,
                config,
                Collections.emptyList(),
                Collections.emptyList(),
                null,
                systemInstruction
        );
        return GenerativeModelFutures.from(model);
    }

    /**
     * Restores prior non-error conversation turns into multi-turn Gemini context.
     * Enforces alternating user/model ordering starting with "user" and ending with "model".
     */
    public void restoreHistory(List<ChatTurn> turns) {
        synchronized (historyLock) {
            chatHistory.clear();
            if (turns == null || turns.isEmpty()) {
                return;
            }
            for (ChatTurn turn : turns) {
                if (turn == null || turn.text == null || turn.text.trim().isEmpty()) {
                    continue;
                }
                String clean = turn.text.trim();
                if (turn.fromUser) {
                    if (chatHistory.isEmpty() || "model".equals(chatHistory.get(chatHistory.size() - 1).getRole())) {
                        chatHistory.add(buildContent("user", clean));
                    } else {
                        // Replace dangling previous user message to preserve alternation.
                        chatHistory.set(chatHistory.size() - 1, buildContent("user", clean));
                    }
                } else if (!chatHistory.isEmpty()
                        && "user".equals(chatHistory.get(chatHistory.size() - 1).getRole())) {
                    chatHistory.add(buildContent("model", clean));
                }
            }
            // Drop dangling trailing user message so next turn stays strictly valid.
            if (!chatHistory.isEmpty() && "user".equals(chatHistory.get(chatHistory.size() - 1).getRole())) {
                chatHistory.remove(chatHistory.size() - 1);
            }
            trimHistoryLocked();
        }
    }

    public void clearHistory() {
        synchronized (historyLock) {
            chatHistory.clear();
        }
    }

    public int getHistorySize() {
        synchronized (historyLock) {
            return chatHistory.size();
        }
    }

    private void trimHistoryLocked() {
        while (chatHistory.size() > MAX_HISTORY_TURNS) {
            // Remove oldest user/model pair to keep history starting with "user".
            chatHistory.remove(0);
            if (!chatHistory.isEmpty() && "model".equals(chatHistory.get(0).getRole())) {
                chatHistory.remove(0);
            }
        }
    }

    @Override
    public void askFarmingAssistant(String question,
                                    String cropContext,
                                    String locationContext,
                                    String languageCode,
                                    Callback callback) {
        sendMessageStream(question, cropContext, locationContext, languageCode, new StreamCallback() {
            @Override
            public void onChunk(String accumulatedText) {
                // Unary compatibility wrapper only delivers final text.
            }

            @Override
            public void onComplete(String fullText) {
                callback.onReply(fullText, false);
            }

            @Override
            public void onError(ErrorKind kind, String technicalDetail) {
                String msg = technicalDetail != null && !technicalDetail.isEmpty()
                        ? technicalDetail
                        : kind.name();
                callback.onReply("AI error: " + msg, false);
            }
        });
    }

    /**
     * Streams a live Gemini multi-turn response with split-timeout failover.
     * Fails over to gemini-3.5-flash-lite only before any visible chunk is emitted
     * and only on transient errors (timeout, 429, 503, 504).
     */
    public void sendMessageStream(String question,
                                  String cropContext,
                                  String locationContext,
                                  String languageCode,
                                  StreamCallback callback) {
        if (executor.isShutdown()) {
            return;
        }
        final String cleanQuestion = question != null ? question.trim() : "";
        final String lang = LocaleHelper.normalizeCode(languageCode);
        final String langName = languageNameForPrompt(lang);
        final String promptText = buildPrompt(cleanQuestion, cropContext, locationContext, langName);
        final Content userPromptContent = buildContent("user", promptText);

        executor.execute(() -> {
            List<Content> snapshot;
            synchronized (historyLock) {
                snapshot = new ArrayList<>(chatHistory);
            }
            try {
                String fullText = runStreamWithFailover(snapshot, userPromptContent, callback);
                if (fullText != null && !fullText.trim().isEmpty()) {
                    String trimmed = fullText.trim();
                    synchronized (historyLock) {
                        chatHistory.add(buildContent("user", cleanQuestion));
                        chatHistory.add(buildContent("model", trimmed));
                        trimHistoryLocked();
                    }
                    callback.onComplete(trimmed);
                } else {
                    callback.onError(ErrorKind.EMPTY, "Model returned an empty response.");
                }
            } catch (Exception e) {
                ErrorKind kind = classifyError(e);
                Log.e(TAG, "Gemini streaming failed [" + kind + "]", e);
                callback.onError(kind, extractSafeMessage(e));
            }
        });
    }

    private String runStreamWithFailover(List<Content> historySnapshot,
                                         Content promptContent,
                                         StreamCallback callback) throws Exception {
        StringBuilder primaryAccumulated = new StringBuilder();
        try {
            return streamWithTimeout(
                    getPrimaryModel(),
                    historySnapshot,
                    promptContent,
                    PRIMARY_TIMEOUT_MS,
                    primaryAccumulated,
                    callback
            );
        } catch (TimeoutException te) {
            if (primaryAccumulated.length() > 0) {
                throw te;
            }
            Log.w(TAG, "Primary model timed out before emitting text; falling back to " + FALLBACK_MODEL, te);
        } catch (Exception e) {
            if (primaryAccumulated.length() > 0 || !isTransientFailure(e)) {
                throw e;
            }
            Log.w(TAG, "Primary model hit transient error before emitting text; falling back to " + FALLBACK_MODEL, e);
        }

        StringBuilder fallbackAccumulated = new StringBuilder();
        return streamWithTimeout(
                getFallbackModel(),
                historySnapshot,
                promptContent,
                FALLBACK_TIMEOUT_MS,
                fallbackAccumulated,
                callback
        );
    }

    private String streamWithTimeout(GenerativeModelFutures model,
                                     List<Content> historySnapshot,
                                     Content promptContent,
                                     long timeoutMs,
                                     StringBuilder accumulated,
                                     StreamCallback callback) throws Exception {
        ChatFutures chat = model.startChat(historySnapshot);
        Publisher<GenerateContentResponse> publisher = chat.sendMessageStream(promptContent);

        final CountDownLatch done = new CountDownLatch(1);
        final AtomicReference<Subscription> subRef = new AtomicReference<>();
        final AtomicReference<Throwable> errorRef = new AtomicReference<>();

        publisher.subscribe(new Subscriber<GenerateContentResponse>() {
            @Override
            public void onSubscribe(Subscription s) {
                subRef.set(s);
                s.request(Long.MAX_VALUE);
            }

            @Override
            public void onNext(GenerateContentResponse response) {
                if (response == null) return;
                String delta = response.getText();
                if (delta != null && !delta.isEmpty()) {
                    String snapshotText;
                    synchronized (accumulated) {
                        accumulated.append(delta);
                        snapshotText = accumulated.toString();
                    }
                    callback.onChunk(snapshotText);
                }
            }

            @Override
            public void onError(Throwable t) {
                errorRef.set(t);
                done.countDown();
            }

            @Override
            public void onComplete() {
                done.countDown();
            }
        });

        boolean completed;
        try {
            completed = done.await(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException ie) {
            Subscription sub = subRef.get();
            if (sub != null) sub.cancel();
            Thread.currentThread().interrupt();
            throw ie;
        }

        if (!completed) {
            Subscription sub = subRef.get();
            if (sub != null) sub.cancel();
            throw new TimeoutException("Gemini stream timed out after " + timeoutMs + "ms");
        }

        Throwable error = errorRef.get();
        if (error != null) {
            if (error instanceof Exception) {
                throw (Exception) error;
            }
            throw new RuntimeException(error);
        }

        synchronized (accumulated) {
            return accumulated.toString();
        }
    }

    public static ErrorKind classifyError(Throwable error) {
        Throwable cur = error;
        while (cur != null) {
            if (cur instanceof UnknownHostException
                    || cur instanceof ConnectException
                    || cur instanceof NoRouteToHostException) {
                return ErrorKind.NO_INTERNET;
            }
            if (cur instanceof TimeoutException
                    || cur instanceof RequestTimeoutException
                    || cur instanceof SocketTimeoutException) {
                return ErrorKind.TIMEOUT;
            }
            if (cur instanceof PermissionMissingException || cur instanceof InvalidAPIKeyException) {
                return ErrorKind.APP_CHECK;
            }
            if (cur instanceof PromptBlockedException
                    || cur instanceof ContentBlockedException
                    || cur instanceof ResponseStoppedException) {
                return ErrorKind.BLOCKED;
            }
            if (cur instanceof QuotaExceededException) {
                return ErrorKind.BUSY_QUOTA;
            }
            if (cur instanceof ServiceDisabledException || cur instanceof APINotConfiguredException) {
                return ErrorKind.SERVICE_ERROR;
            }
            String msg = cur.getMessage() != null ? cur.getMessage().toLowerCase(Locale.ROOT) : "";
            if (msg.contains("app check") || msg.contains("attestation") || msg.contains("recaptcha")
                    || msg.contains("403") || msg.contains("401")) {
                return ErrorKind.APP_CHECK;
            }
            if (cur instanceof SocketException
                    && (msg.contains("network is unreachable") || msg.contains("enetunreach")
                    || msg.contains("connection reset") || msg.contains("no route"))) {
                return ErrorKind.NO_INTERNET;
            }
            if (msg.contains("unable to resolve host") || msg.contains("no address associated")
                    || msg.contains("network is unreachable") || msg.contains("failed to connect")) {
                return ErrorKind.NO_INTERNET;
            }
            if (msg.contains("deadline exceeded") || msg.contains("timed out")) {
                return ErrorKind.TIMEOUT;
            }
            if (TRANSIENT_HTTP.matcher(msg).find()) {
                return ErrorKind.BUSY_QUOTA;
            }
            for (String phrase : TRANSIENT_PHRASES) {
                if (msg.contains(phrase)) {
                    return ErrorKind.BUSY_QUOTA;
                }
            }
            cur = cur.getCause();
        }
        return ErrorKind.SERVICE_ERROR;
    }

    public static boolean isTransientFailure(Throwable error) {
        ErrorKind kind = classifyError(error);
        if (kind == ErrorKind.APP_CHECK
                || kind == ErrorKind.NO_INTERNET
                || kind == ErrorKind.BLOCKED
                || kind == ErrorKind.EMPTY) {
            return false;
        }
        Throwable cur = error;
        while (cur != null) {
            if (cur instanceof ServiceDisabledException || cur instanceof APINotConfiguredException) {
                return false;
            }
            if (cur instanceof RequestTimeoutException
                    || cur instanceof QuotaExceededException
                    || cur instanceof TimeoutException
                    || cur instanceof SocketTimeoutException) {
                return true;
            }
            if (cur instanceof ServerException || cur instanceof FirebaseAIException) {
                String msg = cur.getMessage() != null ? cur.getMessage().toLowerCase(Locale.ROOT) : "";
                if (msg.contains("app check") || NON_TRANSIENT_HTTP.matcher(msg).find()) {
                    return false;
                }
                if (TRANSIENT_HTTP.matcher(msg).find()) {
                    return true;
                }
                for (String phrase : TRANSIENT_PHRASES) {
                    if (msg.contains(phrase)) {
                        return true;
                    }
                }
            }
            cur = cur.getCause();
        }
        return false;
    }

    public static String extractSafeMessage(Throwable error) {
        if (error == null) return "Unknown error";
        String msg = error.getLocalizedMessage();
        if (msg == null || msg.trim().isEmpty()) {
            msg = error.getClass().getSimpleName();
        }
        return msg.trim();
    }

    public static String languageNameForPrompt(String code) {
        switch (LocaleHelper.normalizeCode(code)) {
            case "te": return "Telugu";
            case "hi": return "Hindi";
            case "ta": return "Tamil";
            case "kn": return "Kannada";
            default: return "English";
        }
    }

    public static String buildPrompt(String question, String crop, String location, String langName) {
        StringBuilder sb = new StringBuilder();
        sb.append("Respond clearly in ").append(langName).append(".\n");
        if (crop != null && !crop.trim().isEmpty()) {
            sb.append("Farmer's crop: ").append(crop.trim()).append("\n");
        }
        if (location != null && !location.trim().isEmpty()) {
            sb.append("Location: ").append(location.trim()).append("\n");
        }
        sb.append("Question: ").append(question != null ? question.trim() : "");
        return sb.toString();
    }

    private static Content buildContent(String role, String text) {
        return new Content.Builder()
                .setRole(role)
                .addText(text)
                .build();
    }

    public void shutdown() {
        executor.shutdownNow();
    }
}
