package vn.songtu.clinic.domain.billing;

import java.nio.charset.StandardCharsets;

/** Chuỗi VietQR động theo chuẩn EMVCo của NAPAS: đúng số tiền và mã phiếu (TP-02). */
public final class VietQr {

    private static final String NAPAS = "A000000727";
    private static final String TO_ACCOUNT = "QRIBFTTA";

    private VietQr() { }

    /** @param note chỉ gồm chữ không dấu, số và khoảng trắng, tối đa 25 ký tự */
    public static String payload(String bankBin, String account, long amount, String note) {
        if (amount <= 0) throw new IllegalArgumentException("Số tiền phải lớn hơn 0.");
        if (!note.matches("[A-Za-z0-9 ]{1,25}")) throw new IllegalArgumentException("Nội dung chuyển khoản không hợp lệ.");
        String beneficiary = field("00", bankBin) + field("01", account);
        String merchant = field("00", NAPAS) + field("01", beneficiary) + field("02", TO_ACCOUNT);
        String body = field("00", "01") + field("01", "12") + field("38", merchant) + field("53", "704") + field("54", Long.toString(amount))
            + field("58", "VN") + field("62", field("08", note)) + "6304";
        return body + String.format("%04X", crc(body));
    }

    private static String field(String id, String value) { return id + String.format("%02d", value.length()) + value; }

    /** CRC-16/CCITT-FALSE. */
    static int crc(String text) {
        int crc = 0xFFFF;
        for (byte b : text.getBytes(StandardCharsets.US_ASCII)) {
            crc ^= (b & 0xFF) << 8;
            for (int i = 0; i < 8; i++) crc = (crc & 0x8000) != 0 ? crc << 1 ^ 0x1021 : crc << 1;
            crc &= 0xFFFF;
        }
        return crc;
    }
}
