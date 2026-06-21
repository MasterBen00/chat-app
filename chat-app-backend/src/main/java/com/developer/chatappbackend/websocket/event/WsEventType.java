package com.developer.chatappbackend.websocket.event;

/** The closed set of real-time event names carried in {@link WsEvent#event()}. */
public enum WsEventType {
    MESSAGE_SENT,
    MESSAGE_EDITED,
    MESSAGE_DELETED,
    MESSAGE_DELIVERED,
    MESSAGE_READ,
    TYPING_STARTED,
    TYPING_STOPPED,
    USER_ONLINE,
    USER_OFFLINE,
    /** WebRTC call signaling; the specific step lives in the payload's {@code type}. */
    CALL_SIGNAL
}
