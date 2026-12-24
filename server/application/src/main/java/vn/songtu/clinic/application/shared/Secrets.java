package vn.songtu.clinic.application.shared;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/** Token ngẫu nhiên và dạng băm để lưu. CSDL không bao giờ giữ bản rõ. */
public final class Secrets {

    private static final SecureRandom RANDOM = new SecureRandom();

    private Secrets() { }

    public static String token() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static String sixDigits() { return String.format("%06d", RANDOM.nextInt(1_000_000)); }

    public static int below(int bound) { return RANDOM.nextInt(bound); }

    public static String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
