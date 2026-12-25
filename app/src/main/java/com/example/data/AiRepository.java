package com.example.data;

public interface AiRepository {
    interface Callback {
        void onReply(String text, boolean isSampleFallback);
    }

    void askFarmingAssistant(String question, String cropContext, String locationContext,
                             String languageCode, Callback callback);
}
