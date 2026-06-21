package com.developer.chatappbackend.common;

import java.security.SecureRandom;
import java.util.UUID;

/**
 * Generates time-ordered UUIDv7 values (RFC 9562).
 * <p>
 * v7 embeds a 48-bit Unix millisecond timestamp in the high bits, so generated
 * IDs are monotonically increasing over time. That makes them far friendlier to
 * B-tree indexes than random v4 UUIDs (fewer page splits, better locality) while
 * remaining globally unique and non-enumerable in URLs.
 */
public final class Uuids {

    private static final SecureRandom RANDOM = new SecureRandom();

    private Uuids() {
    }

    public static UUID v7() {
        final long timestamp = System.currentTimeMillis();
        final byte[] rand = new byte[10];
        RANDOM.nextBytes(rand);

        // High 64 bits: 48-bit timestamp | version(7) | 12 bits randomness
        long msb = (timestamp & 0x0000_FFFF_FFFF_FFFFL) << 16;
        msb |= 0x0000_0000_0000_7000L;                 // version 7
        msb |= ((long) (rand[0] & 0x0F) << 8) | (rand[1] & 0xFF);

        // Low 64 bits: variant(10) | 62 bits randomness
        long lsb = 0;
        for (int i = 2; i < 10; i++) {
            lsb = (lsb << 8) | (rand[i] & 0xFF);
        }
        lsb &= 0x3FFF_FFFF_FFFF_FFFFL;                  // clear top two bits
        lsb |= 0x8000_0000_0000_0000L;                  // variant 10

        return new UUID(msb, lsb);
    }
}
