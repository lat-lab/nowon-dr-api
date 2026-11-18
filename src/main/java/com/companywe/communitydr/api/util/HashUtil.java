package com.companywe.communitydr.api.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.regex.Pattern;

public final class HashUtil {
    private HashUtil() {}

    private static final Pattern MD5_HEX = Pattern.compile("^[0-9a-fA-F]{32}$");
    private static final String TEMP_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    /** 화면이 보내는 비밀번호는 MD5 hex(32자)다. 그 모양이 맞는지 확인한다. */
    public static boolean isMd5Hex(String value) {
        return value != null && MD5_HEX.matcher(value).matches();
    }

    /** 화면과 같은 방식의 MD5 hex (소문자) */
    public static String md5Hex(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("MD5").digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** 임시 비밀번호 (헷갈리는 글자 0, O, 1, l, I 는 뺀다) */
    public static String randomPassword(int length) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < length; i++) sb.append(TEMP_CHARS.charAt(RANDOM.nextInt(TEMP_CHARS.length())));
        return sb.toString();
    }
}
