package com.samarpit.sabha.util;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("FieldCryptoUtil (AES-256-GCM PII Encryption) Tests")
class FieldCryptoUtilTest {

    @AfterEach
    void resetKey() {
        FieldCryptoUtil.configureKey(null);
    }

    @Test
    void encryptsWithRandomIvAndDecryptsCleanly() {
        FieldCryptoUtil.configureKey("unit-test-secret-key-256bit-material");
        assertTrue(FieldCryptoUtil.isEnabled());

        String c1 = FieldCryptoUtil.encrypt("9876543210");
        String c2 = FieldCryptoUtil.encrypt("9876543210");

        assertTrue(c1.startsWith("enc:v1:"));
        assertFalse(c1.contains("9876543210"));
        assertNotEquals(c1, c2, "GCM must use a fresh random 96-bit IV per write");

        assertEquals("9876543210", FieldCryptoUtil.decrypt(c1));
        assertEquals("9876543210", FieldCryptoUtil.decrypt(c2));
    }

    @Test
    void detectsCiphertextTamperingViaGcmAuthTag() {
        FieldCryptoUtil.configureKey("tamper-test-key");
        String ct = FieldCryptoUtil.encrypt("Iraniwadi Hall, Mumbai");

        // Flip a character inside the Base64 payload
        char[] chars = ct.toCharArray();
        int idx = chars.length - 4;
        chars[idx] = (chars[idx] == 'A') ? 'B' : 'A';
        String tampered = new String(chars);

        assertEquals("[Decryption Error]", FieldCryptoUtil.decrypt(tampered));
    }

    @Test
    void preservesLegacyPlaintextAndIdempotentEncrypt() {
        FieldCryptoUtil.configureKey("migration-key");
        assertEquals("Legacy Plaintext Address", FieldCryptoUtil.decrypt("Legacy Plaintext Address"));

        String encrypted = FieldCryptoUtil.encrypt("9900112233");
        assertEquals(encrypted, FieldCryptoUtil.encrypt(encrypted), "Already-encrypted value must not double-encrypt");
    }

    @Test
    void passthroughWhenDisabled() {
        FieldCryptoUtil.configureKey("");
        assertFalse(FieldCryptoUtil.isEnabled());
        assertEquals("9988776655", FieldCryptoUtil.encrypt("9988776655"));
        assertEquals("9988776655", FieldCryptoUtil.decrypt("9988776655"));
    }
}
