package com.developer.chatappbackend.call;

public enum CallStatus {
    RINGING,
    ANSWERED,
    ENDED,
    MISSED,
    DECLINED;

    public boolean isTerminal() {
        return this == ENDED || this == MISSED || this == DECLINED;
    }
}
