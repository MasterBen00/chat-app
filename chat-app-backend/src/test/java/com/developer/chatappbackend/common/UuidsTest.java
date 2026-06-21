package com.developer.chatappbackend.common;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class UuidsTest {

    @Test
    void generatesValidVersion7Variant() {
        UUID id = Uuids.v7();
        assertThat(id.version()).isEqualTo(7);
        assertThat(id.variant()).isEqualTo(2); // IETF (RFC 9562) variant
    }

    @Test
    void isUnique() {
        UUID first = Uuids.v7();
        UUID second = Uuids.v7();
        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void isTimeOrderedAcrossMillis() throws InterruptedException {
        UUID first = Uuids.v7();
        Thread.sleep(2); // ensure the embedded millisecond timestamp advances
        UUID second = Uuids.v7();
        // Compare the 48-bit timestamp prefix in the most-significant bits.
        long t1 = first.getMostSignificantBits() >>> 16;
        long t2 = second.getMostSignificantBits() >>> 16;
        assertThat(t2).isGreaterThan(t1);
    }
}
