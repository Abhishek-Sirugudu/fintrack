package com.fintrack.apiservice.auth.security;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class TotpServiceTest {

    private final TotpService totpService = new TotpService();

    @Test
    void verifyCodeAcceptsValidCodeForCurrentTimeAndRejectsInvalidCode() {
        String secret = totpService.generateSecret();
        Instant now = Instant.ofEpochSecond(1_700_000_000L);
        long bucket = now.getEpochSecond() / 30;
        byte[] keyBytes = decodeBase32ForTest(secret);
        String validCode = totpService.generateCodeForBucket(keyBytes, bucket);

        assertThat(totpService.verifyCode(secret, validCode, now)).isTrue();
        assertThat(totpService.verifyCode(secret, "000000".equals(validCode) ? "000001" : "000000", now)).isFalse();
        assertThat(totpService.buildOtpAuthUri("FinTrack", "alice", secret))
                .contains("otpauth://totp/FinTrack:alice")
                .contains("secret=" + secret);
    }

    private byte[] decodeBase32ForTest(String secret) {
        String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
        byte[] out = new byte[(secret.length() * 5) / 8];
        int buffer = 0;
        int bitsLeft = 0;
        int idx = 0;
        for (char c : secret.toCharArray()) {
            buffer = (buffer << 5) | alphabet.indexOf(c);
            bitsLeft += 5;
            if (bitsLeft >= 8) {
                out[idx++] = (byte) ((buffer >> (bitsLeft - 8)) & 0xFF);
                bitsLeft -= 8;
            }
        }
        return out;
    }
}
