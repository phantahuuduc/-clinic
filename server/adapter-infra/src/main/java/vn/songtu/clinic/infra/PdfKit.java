package vn.songtu.clinic.infra;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.lowagie.text.pdf.draw.LineSeparator;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import vn.songtu.clinic.domain.clinic.ClinicSettings;

/** Phông có dấu tiếng Việt và vài khối dùng chung cho đơn thuốc, biên lai. */
final class PdfKit {

    static final Color INK = new Color(0x12, 0x30, 0x3F);
    static final Color BLUE = new Color(0x0F, 0x5F, 0x94);
    static final Color GREY = new Color(0x5A, 0x6B, 0x75);

    private static final BaseFont REGULAR = load("NotoSans-Regular.ttf");
    private static final BaseFont BOLD = load("NotoSans-Bold.ttf");

    private PdfKit() { }

    private static BaseFont load(String name) {
        try (InputStream in = PdfKit.class.getResourceAsStream("/fonts/" + name)) {
            return BaseFont.createFont(name, BaseFont.IDENTITY_H, BaseFont.EMBEDDED, true, in.readAllBytes(), null);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (DocumentException e) {
            throw new IllegalStateException(e);
        }
    }

    static Font regular(float size) { return new Font(REGULAR, size, Font.NORMAL, INK); }
    static Font bold(float size) { return new Font(BOLD, size, Font.NORMAL, INK); }
    static Font blue(float size) { return new Font(BOLD, size, Font.NORMAL, BLUE); }
    static Font grey(float size) { return new Font(REGULAR, size, Font.NORMAL, GREY); }

    interface Body {
        void write(Document doc) throws DocumentException;
    }

    static byte[] render(Rectangle page, String title, Body body) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(page, 28, 28, 24, 24);
        try {
            PdfWriter.getInstance(doc, out);
            doc.addTitle(title);
            doc.open();
            body.write(doc);
        } catch (DocumentException e) {
            throw new IllegalStateException(e);
        }
        doc.close();
        return out.toByteArray();
    }

    static Paragraph line(Phrase phrase, int align, float before) {
        Paragraph p = new Paragraph(phrase);
        p.setAlignment(align);
        p.setSpacingBefore(before);
        p.setLeading(0, 1.35f); // dấu tiếng Việt cao hơn chữ Latinh thường
        return p;
    }

    /** “Nhãn: giá trị”, nhãn xám. */
    static Paragraph field(String label, String value) {
        Phrase p = new Phrase();
        p.add(new Chunk(label + ": ", grey(9)));
        p.add(new Chunk(value == null || value.isBlank() ? "—" : value, regular(9)));
        return line(p, Element.ALIGN_LEFT, 1);
    }

    static void letterhead(Document doc, ClinicSettings.Info clinic) throws DocumentException {
        doc.add(line(new Phrase(clinic.name(), blue(13)), Element.ALIGN_LEFT, 0));
        doc.add(line(new Phrase(clinic.address() + "  |  " + clinic.hotline(), grey(8)), Element.ALIGN_LEFT, 0));
        doc.add(new Chunk(new LineSeparator(0.6f, 100, BLUE, Element.ALIGN_CENTER, -4)));
    }

    static PdfPTable table(float... widths) {
        PdfPTable t = new PdfPTable(widths);
        t.setWidthPercentage(100);
        return t;
    }

    static PdfPCell cell(Phrase phrase, int align, boolean ruled) {
        PdfPCell c = new PdfPCell(phrase);
        c.setBorder(ruled ? Rectangle.BOTTOM : Rectangle.NO_BORDER);
        c.setBorderColor(new Color(0xD5, 0xE0, 0xE6));
        c.setHorizontalAlignment(align);
        c.setLeading(0, 1.3f);
        c.setPadding(3);
        c.setPaddingBottom(5);
        return c;
    }
}
