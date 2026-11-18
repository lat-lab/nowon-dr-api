package com.companywe.communitydr.api.util;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class MobileNumberCipherTest {
    private final MobileNumberCipher cipher = new MobileNumberCipher(Base64.getEncoder().encodeToString(new byte[32]));

    @Test
    void 암호화한_값은_원문과_다르고_복호화하면_원문이_된다() {
        String encrypted = cipher.encrypt("010-1234-5678");

        assertTrue(cipher.isEncrypted(encrypted));
        assertFalse(encrypted.contains("1234"));
        assertEquals("010-1234-5678", cipher.decrypt(encrypted));
    }

    @Test
    void 같은_번호도_암호화할_때마다_다른_값이_된다() {
        assertNotEquals(cipher.encrypt("010-1234-5678"), cipher.encrypt("010-1234-5678"));
    }

    @Test
    void 평문은_복호화해도_그대로다() {
        assertFalse(cipher.isEncrypted("010-1234-5678"));
        assertEquals("010-1234-5678", cipher.decrypt("010-1234-5678"));
    }

    @Test
    void 키_길이가_32바이트가_아니면_거부한다() {
        assertThrows(IllegalArgumentException.class,
                () -> new MobileNumberCipher(Base64.getEncoder().encodeToString(new byte[16])));
    }

    @Test
    void 비교용_번호는_숫자만_남긴다() {
        assertEquals("01012345678", MobileNumberCipher.normalize("010-1234-5678"));
        assertEquals("01012345678", MobileNumberCipher.normalize("010 1234 5678"));
        assertEquals("01012345678", MobileNumberCipher.normalize("+82 10-1234-5678"));
        assertEquals("", MobileNumberCipher.normalize(null));
    }
}
