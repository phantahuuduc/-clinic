package vn.songtu.clinic.infra;

import static vn.songtu.clinic.infra.PdfKit.*;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.PageSize;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPTable;
import vn.songtu.clinic.application.clinical.out.PrescriptionPrinter;
import vn.songtu.clinic.domain.clinical.DrugLine;
import vn.songtu.clinic.domain.shared.VnTime;

/** Đơn thuốc khổ A5 (KB-05). */
public final class PdfPrescriptionPrinter implements PrescriptionPrinter {

    @Override
    public byte[] print(Sheet s) { return render(PageSize.A5, "Đơn thuốc " + s.code(), doc -> body(doc, s)); }

    private static void body(Document doc, Sheet s) throws DocumentException {
        letterhead(doc, s.clinic());
        doc.add(line(new Phrase("ĐƠN THUỐC", bold(16)), Element.ALIGN_CENTER, 6));
        doc.add(line(new Phrase("Số " + s.code() + (s.replaced() ? "  (ĐÃ ĐƯỢC THAY BẰNG ĐƠN KHÁC)" : ""), s.replaced() ? bold(9) : grey(9)), Element.ALIGN_CENTER, 0));

        PdfPTable who = table(3, 2);
        who.setSpacingBefore(6);
        pair(who, "Họ tên", s.patientName(), "Mã hồ sơ", s.patientCode());
        pair(who, "Tuổi", s.age() + (s.weightKg() == null ? "" : ", nặng " + trim(s.weightKg()) + " kg"), "Giới tính", s.gender());
        pair(who, "Số định danh", s.identityNo(), "Điện thoại", s.phone());
        doc.add(who);
        doc.add(field("Nơi ở", s.address()));
        if (s.companion() != null) doc.add(field("Người đưa trẻ đi khám", s.companion()));
        doc.add(field("Chẩn đoán", s.diagnosis()));

        PdfPTable drugs = table(1, 12, 4);
        drugs.setSpacingBefore(8);
        int no = 1;
        for (DrugLine d : s.items()) {
            Phrase what = new Phrase(13f);
            what.add(new Chunk(d.name() + " ", bold(10)));
            what.add(new Chunk("(" + d.ingredient() + " " + d.strength() + ")\n", grey(8.5f)));
            String schedule = d.schedule();
            String how = d.route() + (schedule.isEmpty() ? "" : ". " + schedule) + (d.instruction() == null || d.instruction().isBlank() ? "" : ". " + d.instruction()) + ". Dùng " + d.days() + " ngày.";
            what.add(new Chunk(how, regular(9)));
            drugs.addCell(cell(new Phrase(no++ + ".", bold(10)), Element.ALIGN_LEFT, true));
            drugs.addCell(cell(what, Element.ALIGN_LEFT, true));
            drugs.addCell(cell(new Phrase(String.format("%02d", d.finalQuantity()) + " " + d.unit(), bold(10)), Element.ALIGN_RIGHT, true));
        }
        doc.add(drugs);
        doc.add(line(new Phrase("Cộng " + s.items().size() + " khoản.", grey(9)), Element.ALIGN_LEFT, 2));
        if (s.note() != null) doc.add(field("Ghi chú", s.note()));
        if (s.advice() != null && !s.advice().isBlank()) doc.add(field("Lời dặn", s.advice()));
        if (s.followUp() != null) doc.add(field("Tái khám", VnTime.date(s.followUp()) + ". Khám lại xin mang theo đơn này."));

        PdfPTable sign = table(1, 1);
        sign.setSpacingBefore(10);
        sign.setKeepTogether(true);
        sign.addCell(cell(new Phrase("", regular(9)), Element.ALIGN_LEFT, false));
        Phrase by = new Phrase(13f);
        by.add(new Chunk(VnTime.full(s.issuedAt()) + "\n", grey(8.5f)));
        by.add(new Chunk("Bác sĩ khám bệnh\n\n\n\n", bold(9)));
        by.add(new Chunk(s.doctorTitle() + " " + s.doctorName() + "\n", bold(10)));
        by.add(new Chunk("Số chứng chỉ hành nghề " + s.licenseNo(), grey(8)));
        sign.addCell(cell(by, Element.ALIGN_CENTER, false));
        doc.add(sign);
    }

    private static void pair(PdfPTable t, String l1, String v1, String l2, String v2) {
        var a = cell(field(l1, v1), Element.ALIGN_LEFT, false);
        var b = cell(field(l2, v2), Element.ALIGN_LEFT, false);
        a.setPadding(0);
        b.setPadding(0);
        t.addCell(a);
        t.addCell(b);
    }

    private static String trim(double v) { return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v).replace('.', ','); }
}
