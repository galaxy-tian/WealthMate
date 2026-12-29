package com.example.advisor.ai.client;

public class DifyChatException extends RuntimeException {

    public DifyChatException(String message) {
        super(message);
    }

    public DifyChatException(String message, Throwable cause) {
        super(message, cause);
    }
}
