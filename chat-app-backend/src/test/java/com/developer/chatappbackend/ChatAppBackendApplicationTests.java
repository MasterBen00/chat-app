package com.developer.chatappbackend;

import com.developer.chatappbackend.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;

/** Verifies the full Spring context boots against real Postgres + Redis (Testcontainers). */
class ChatAppBackendApplicationTests extends AbstractIntegrationTest {

    @Test
    void contextLoads() {
    }

}
