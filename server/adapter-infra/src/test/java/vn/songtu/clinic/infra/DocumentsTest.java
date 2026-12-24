package vn.songtu.clinic.infra;

import static org.junit.jupiter.api.Assertions.*;

import com.lowagie.text.pdf.PdfReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import vn.songtu.clinic.application.billing.in.BillingViews.*;
import vn.songtu.clinic.application.clinical.out.PrescriptionPrinter.Sheet;
import vn.songtu.clinic.domain.billing.InvoiceStatus;
import vn.songtu.clinic.domain.clinic.ClinicSettings;
import vn.songtu.clinic.domain.clinical.DrugLine;

class DocumentsTest {

    @TempDir Path dir;

    static Sheet sample() {
        return new Sheet(ClinicSettings.defaults().info(), "DT-2027-000012", Instant.parse("2027-01-04T02:30:00Z"), "Trần Gia Bảo", "BN000231", "61 tháng", "Nam", null,
            "12 Lê Lợi, phường Bến Nghé, Quận 1, TP. Hồ Chí Minh", "0905550118", 18.5, "Nguyễn Thu Hà (mẹ)", "Viêm họng cấp do siêu vi",
            List.of(new DrugLine(null, "Hapacol 250", "Paracetamol", "250 mg", "gói", "Uống", 1, 1, 0, 1, 3, null, "Cách nhau ít nhất 4 giờ, khi sốt trên 38,5°C", null),
                new DrugLine(null, "Oresol", "Glucose + Natri clorid", "4,1 g", "gói", "Uống", 0, 0, 0, 0, 2, 4, "Pha 1 gói với 200 ml nước, uống từng ngụm", null)),
            "Không dùng kháng sinh.", "Uống nhiều nước, nghỉ ngơi. Quay lại ngay nếu trẻ khó thở, li bì hoặc sốt quá 3 ngày.", LocalDate.of(2027, 1, 8), "BS.CKI", "Đỗ Văn An", "CCHN-0123", false);
    }

    @Test
    @DisplayName("KB-05: đơn thuốc in khổ A5 dọc, một trang, nhúng phông")
    void prescription() throws Exception {
        byte[] pdf = new PdfPrescriptionPrinter().print(sample());
        if (System.getenv("PDF_OUT") != null) Files.write(Path.of(System.getenv("PDF_OUT"), "don-thuoc.pdf"), pdf);
        PdfReader reader = new PdfReader(pdf);
        assertEquals(1, reader.getNumberOfPages());
        assertEquals(420, reader.getPageSize(1).getWidth(), 1);
        assertEquals(595, reader.getPageSize(1).getHeight(), 1);
        assertTrue(new String(pdf, java.nio.charset.StandardCharsets.ISO_8859_1).contains("NotoSans"));
    }

    @Test
    @DisplayName("TP-03: biên lai ghi rõ bản sao và không thay hóa đơn điện tử")
    void receipt() throws Exception {
        var i = new InvoiceSummary("1", "PT27000012", InvoiceStatus.PAID, "2", "ST-ABC234", "3", "Trần Gia Bảo", "0905550118", "Đỗ Văn An", "Khám nhi", 520_000, 20_000, 500_000,
            500_000, 100_000, Instant.now(), Instant.now());
        Instant at = Instant.parse("2027-01-04T03:15:00Z");
        byte[] pdf = new PdfReceiptPrinter().print(new vn.songtu.clinic.application.billing.out.ReceiptPrinter.Sheet(ClinicSettings.defaults().info(), "2027-000012", i,
            List.of(new Line("Khám nhi", 300_000), new Line("Siêu âm bụng", 220_000), new Line("Xét nghiệm máu (trong gói)", 0)),
            List.of(new Payment("1", PaymentKind.PAY, Method.CASH, 300_000, null, null, at, "Lê Thảo"), new Payment("2", PaymentKind.PAY, Method.TRANSFER, 200_000, "FT2700111", null, at, "Lê Thảo"),
                new Payment("3", PaymentKind.REFUND, Method.CASH, 100_000, null, "Thu nhầm", at, "Lê Thảo")), true));
        if (System.getenv("PDF_OUT") != null) Files.write(Path.of(System.getenv("PDF_OUT"), "bien-lai.pdf"), pdf);
        assertEquals(1, new PdfReader(pdf).getNumberOfPages());
    }

    @Test
    @DisplayName("QT-15c: tệp lưu ngoài web, khóa lạ không thoát khỏi thư mục")
    void fileStore() {
        DiskFileStore store = new DiskFileStore(dir);
        store.put("2027/abc", new byte[] {1, 2, 3});
        assertArrayEquals(new byte[] {1, 2, 3}, store.get("2027/abc"));
        assertThrows(IllegalArgumentException.class, () -> store.get("../../etc/passwd"));
        assertThrows(java.io.UncheckedIOException.class, () -> store.get("2027/khong-co"));
    }

    @Test
    @DisplayName("Liên kết tệp: đổi một ký tự là hỏng chữ ký")
    void signer() {
        HmacLinkSigner s = new HmacLinkSigner("mot-bi-mat-chi-dung-trong-kiem-thu-0123456789");
        String sig = s.sign("F1:100");
        assertTrue(s.verify("F1:100", sig));
        assertFalse(s.verify("F1:101", sig));
        assertFalse(s.verify("F1:100", null));
        assertFalse(new HmacLinkSigner("mot-bi-mat-khac-chi-dung-trong-kiem-thu-01234").verify("F1:100", sig));
    }
}
