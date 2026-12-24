package vn.songtu.clinic.application.clinical.out;

public interface LinkSigner {

    String sign(String value);

    /** So sánh trong thời gian không đổi. */
    boolean verify(String value, String signature);
}
