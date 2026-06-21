package com.developer.chatappbackend.call;

import java.util.UUID;

/**
 * WebRTC signaling message. The server relays it verbatim (stamping {@code from})
 * to the target user — it never inspects or stores the SDP/ICE. {@code type} is the
 * sub-protocol step: OFFER, ANSWER, ICE, REJECT, CANCEL, END, BUSY.
 */
public record CallSignal(
        String callId,
        String type,
        UUID to,
        String media,        // "audio" | "video"
        String sdp,          // for OFFER / ANSWER
        String candidate,    // for ICE
        UUID from,           // server-stamped on relay (ignored on inbound)
        UUID conversationId  // server-stamped on relay
) {}
