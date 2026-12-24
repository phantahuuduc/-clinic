package vn.songtu.clinic.domain.billing;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class BillingRulesTest {

    @Test
    @DisplayName("QT-17, QT-17b, QT-19b: trạng thái theo số đã thu; tổng bằng 0 là đã thu")
    void status() {
        assertEquals(InvoiceStatus.ISSUED, InvoiceStatus.of(100, 0));
        assertEquals(InvoiceStatus.PARTIAL, InvoiceStatus.of(100, 99));
        assertEquals(InvoiceStatus.PAID, InvoiceStatus.of(100, 100));
        assertEquals(InvoiceStatus.PAID, InvoiceStatus.of(0, 0));
        assertTrue(InvoiceStatus.PARTIAL.isPayable() && !InvoiceStatus.DRAFT.isPayable() && !InvoiceStatus.PAID.isPayable());
    }

    @Test
    @DisplayName("TP-02: mã kiểm tra CRC đúng chuẩn CCITT-FALSE")
    void crc() { assertEquals(0x29B1, VietQr.crc("123456789")); }

    @Test
    @DisplayName("TP-02: chuỗi VietQR chứa đúng ngân hàng, tài khoản, số tiền, mã phiếu")
    void vietQr() {
        String qr = VietQr.payload("970436", "1012345678", 565_000, "PT27000123");
        assertTrue(qr.startsWith("00020101021238"));
        assertTrue(qr.contains("0010A000000727" + "0124" + "0006970436" + "01101012345678" + "0208QRIBFTTA"), qr);
        assertTrue(qr.contains("5303704" + "5406565000" + "5802VN" + "6214" + "0810PT27000123" + "6304"), qr);
        assertEquals(VietQr.crc(qr.substring(0, qr.length() - 4)), Integer.parseInt(qr.substring(qr.length() - 4), 16));
        assertThrows(IllegalArgumentException.class, () -> VietQr.payload("970436", "1", 0, "PT"));
        assertThrows(IllegalArgumentException.class, () -> VietQr.payload("970436", "1", 1, "Phiếu"));
    }

    @Test
    void money() { assertEquals("1.250.000đ", Dong.format(1_250_000)); }
}
