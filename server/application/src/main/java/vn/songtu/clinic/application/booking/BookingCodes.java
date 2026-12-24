package vn.songtu.clinic.application.booking;

import vn.songtu.clinic.application.shared.Secrets;

/** Mã hẹn đọc qua điện thoại được: bỏ I, L, O, 0, 1 vì dễ nhầm. */
public final class BookingCodes {

    private static final String LETTERS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";

    private BookingCodes() { }

    public static String next() {
        StringBuilder b = new StringBuilder("ST-");
        for (int i = 0; i < 6; i++) b.append(LETTERS.charAt(Secrets.below(LETTERS.length())));
        return b.toString();
    }
}
