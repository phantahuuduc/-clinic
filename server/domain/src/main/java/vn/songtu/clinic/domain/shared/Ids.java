package vn.songtu.clinic.domain.shared;

import java.security.SecureRandom;

/** Định danh 13 ký tự tăng dần theo thời gian. Xem ADR-0004. */
public final class Ids {

    private static final char[] ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ".toCharArray();
    private static final long EPOCH = 1_735_689_600_000L; // 2025-01-01T00:00:00Z
    private static final int RANDOM_BITS = 22;
    private static final SecureRandom RANDOM = new SecureRandom();

    private static long last;

    private Ids() { }

    /** Hai lần gọi liên tiếp trong cùng một tiến trình luôn cho giá trị tăng dần. */
    public static synchronized String next() {
        long candidate = (System.currentTimeMillis() - EPOCH) << RANDOM_BITS | RANDOM.nextInt(1 << RANDOM_BITS);
        last = candidate > last ? candidate : last + 1 + RANDOM.nextInt(64);
        return encode(last);
    }

    static String encode(long value) {
        char[] out = new char[13];
        for (int i = 12; i >= 0; i--) {
            out[i] = ALPHABET[(int) (value & 31)];
            value >>>= 5;
        }
        return new String(out);
    }
}
