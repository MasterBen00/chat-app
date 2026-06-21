package com.developer.chatappbackend.auth;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** Nightly purge of used/expired email-verification and password-reset tokens. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AccountTokenCleanupJob {

    private final AccountTokenRepository repository;

    @Scheduled(cron = "${app.jobs.account-token-cleanup-cron:0 30 3 * * *}")
    @Transactional
    public void purge() {
        int removed = repository.deleteExpiredOrUsed(Instant.now());
        if (removed > 0) {
            log.info("Purged {} used/expired account tokens", removed);
        }
    }
}
