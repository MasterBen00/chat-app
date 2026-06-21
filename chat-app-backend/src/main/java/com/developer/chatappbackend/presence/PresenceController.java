package com.developer.chatappbackend.presence;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Presence snapshot for initial page load. After this, the client keeps state
 * fresh from USER_ONLINE / USER_OFFLINE events on {@code /topic/presence}.
 */
@RestController
@RequestMapping("/api/v1/presence")
@RequiredArgsConstructor
public class PresenceController {

    private final PresenceService presenceService;

    @GetMapping
    public List<PresencePayload> query(@RequestParam("userIds") List<UUID> userIds) {
        return userIds.stream()
                .map(id -> {
                    boolean online = presenceService.isOnline(id);
                    return new PresencePayload(id, online, online ? null : presenceService.lastSeen(id));
                })
                .toList();
    }
}
