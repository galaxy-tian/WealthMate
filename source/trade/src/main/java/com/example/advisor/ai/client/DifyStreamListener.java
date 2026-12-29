package com.example.advisor.ai.client;

public interface DifyStreamListener {

    void onDelta(String text);

    void onReplace(String text);

    void onCompleted(String conversationId, String messageId);

    default boolean isCancelled() {
        return false;
    }
}
