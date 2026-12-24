package vn.songtu.clinic.infra;

import static vn.songtu.clinic.infra.PdfKit.*;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.PageSize;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPTable;
import vn.songtu.clinic.application.billing.in.BillingViews.InvoiceSummary;
import vn.songtu.clinic.application.billing.in.BillingViews.Line;
import vn.songtu.clinic.application.billing.in.BillingViews.Method;
import vn.songtu.clinic.application.billing.in.BillingViews.Payment;
import vn.songtu.clinic.application.billing.in.BillingViews.PaymentKind;
import vn.songtu.clinic.application.billing.out.ReceiptPrinter;
import vn.songtu.clinic.domain.billing.Dong;
import vn.songtu.clinic.domain.shared.VnTime;

/** Biên lai khổ A5 (TP-03). Ghi rõ không thay hóa đơn điện tử. */
public final class PdfReceiptPrinter implements ReceiptPrinter {

    @Override
    public byte[] print(Sheet s) { return render(PageSize.A5, "Biên lai " + s.number(), doc -> body(doc, s)); }

    private static void body(Document doc, Sheet s) throws DocumentException {
        InvoiceSummary i = s.invoice();
        letterhead(doc, s.clinic());
        doc.add(line(new Phrase("BIÊN LAI THU TIỀN" + (s.copy() ? " (BẢN SAO)" : ""), bold(15)), Element.ALIGN_CENTER, 6));
        doc.add(line(new Phrase("Số " + s.number() + ", phiếu thu " + i.code(), grey(9)), Element.ALIGN_CENTER, 0));
        doc.add(line(new Phrase(" ", grey(4)), Element.ALIGN_LEFT, 0));
        doc.add(field("Người bệnh", i.patientName()));
        doc.add(field("Bác sĩ khám", i.doctorName()));
        doc.add(field("Mã hẹn", i.appointmentCode()));

        PdfPTable t = table(5, 2);
        t.setSpacingBefore(8);
        for (Line l : s.lines()) row(t, l.name(), l.amount(), false);
        if (i.discount() > 0) row(t, "Giảm giá", -i.discount(), false);
        row(t, "Phải trả", i.total(), true);
        for (Payment p : s.payments()) {
            String how = (p.kind() == PaymentKind.PAY ? "Đã thu, " : "Đã hoàn, ") + (p.method() == Method.CASH ? "tiền mặt" : "chuyển khoản " + p.bankRef()) + ", " + VnTime.full(p.at());
            row(t, how, p.kind() == PaymentKind.PAY ? p.amount() : -p.amount(), false);
        }
        long left = i.total() - i.paid();
        if (left > 0) row(t, "Còn nợ", left, true);
        doc.add(t);

        PdfPTable sign = table(1, 1);
        sign.setSpacingBefore(12);
        sign.setKeepTogether(true);
        sign.addCell(cell(new Phrase("Người nộp tiền\n\n\n\n", bold(9)), Element.ALIGN_CENTER, false));
        Phrase cashier = new Phrase();
        cashier.add(new Chunk("Người thu tiền\n\n\n\n", bold(9)));
        cashier.add(new Chunk(s.payments().isEmpty() ? "" : s.payments().getLast().cashierName(), regular(9)));
        sign.addCell(cell(cashier, Element.ALIGN_CENTER, false));
        doc.add(sign);
        doc.add(line(new Phrase("Chứng từ nội bộ của phòng khám, không thay cho hóa đơn điện tử.", grey(8)), Element.ALIGN_CENTER, 8));
    }

    private static void row(PdfPTable t, String name, long amount, boolean strong) {
        t.addCell(cell(new Phrase(name, strong ? bold(10) : regular(9.5f)), Element.ALIGN_LEFT, true));
        t.addCell(cell(new Phrase((amount < 0 ? "-" : "") + Dong.format(Math.abs(amount)), strong ? bold(10) : regular(9.5f)), Element.ALIGN_RIGHT, true));
    }
}
