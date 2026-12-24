package vn.songtu.clinic.domain.billing;

/** Viết số tiền kiểu Việt Nam. */
public final class Dong {

    private Dong() { }

    public static String format(long amount) { return String.format(java.util.Locale.ROOT, "%,d", amount).replace(',', '.') + "đ"; }
}
