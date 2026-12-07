package com.hospital.sanjose.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WerkzeugCompatiblePasswordEncoderTest {
    private final WerkzeugCompatiblePasswordEncoder encoder =
            new WerkzeugCompatiblePasswordEncoder();

    @Test
    void verifiesWerkzeugScryptHashesAndRequestsUpgradeToBcrypt() {
        String hash = "scrypt:32768:8:1$fixed-test-salt$"
                + "430c2761e134f8c56efea268c9e2d4d94db8bf3bd5dbba5816cf6d9f6b671f75"
                + "e8730cd5eda951e0b8e597b39447489c956c55033c001e830911b4845b4547ad";

        assertTrue(encoder.matches("test-password", hash));
        assertFalse(encoder.matches("incorrect-password", hash));
        assertTrue(encoder.upgradeEncoding(hash));
    }

    @Test
    void verifiesWerkzeugPbkdf2Hashes() {
        String hash = "pbkdf2:sha256:1000$fixed-test-salt$"
                + "f4a621fc78521172108c182f08354d5a5b1a1a2e1cb551b06973916b92e34939";

        assertTrue(encoder.matches("test-password", hash));
        assertFalse(encoder.matches("incorrect-password", hash));
    }

    @Test
    void newHashesUseBcrypt() {
        String hash = encoder.encode("test-password");

        assertTrue(hash.startsWith("$2a$"));
        assertTrue(encoder.matches("test-password", hash));
        assertFalse(encoder.matches("incorrect-password", hash));
        assertFalse(encoder.upgradeEncoding(hash));
    }

    @Test
    void verifiesBcryptHashesCreatedByThePythonAccountHelper() {
        String hash = "$2b$12$abcdefghijklmnopqrstuuwr9UXqql7PkGz9zxa0JCN6hf1aOXEb.";

        assertTrue(encoder.matches("test-password", hash));
    }

    @Test
    void rejectsMalformedLegacyHashesWithoutRunningUnboundedWork() {
        assertFalse(encoder.matches(
                "test-password",
                "scrypt:999999999:8:1$salt$430c2761"));
        assertFalse(encoder.matches(
                "test-password",
                "scrypt:131072:16:1$salt$430c2761"));
    }
}
