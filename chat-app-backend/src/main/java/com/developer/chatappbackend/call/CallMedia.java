package com.developer.chatappbackend.call;

public enum CallMedia {
    AUDIO,
    VIDEO;

    public static CallMedia from(String raw) {
        return "video".equalsIgnoreCase(raw) ? VIDEO : AUDIO;
    }
}
