package vn.songtu.clinic.persistence;

import static org.junit.jupiter.api.Assertions.*;
import static vn.songtu.clinic.persistence.World.MONDAY;
import static vn.songtu.clinic.persistence.World.refused;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.songtu.clinic.application.billing.in.BillingUseCases.CloseShift;
import vn.songtu.clinic.application.billing.in.BillingUseCases.PaymentPart;
import vn.songtu.clinic.application.billing.in.BillingViews.*;
import vn.songtu.clinic.application.report.in.ReportUseCases.AuditFilter;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.domain.report.Grouping;
import vn.songtu.clinic.domain.shared.Ids;

class ReportIT {

    private World w;
    private World.Doctor an;
    private World.Doctor binh;
    private Actor ha;

    @BeforeEach
    void start() {
        w = new World();
        an = w.doctor("Đỗ Văn An");
        binh = w.doctor("Lê Thị Bình");
        ha = w.patient("Nguyễn Thu Hà", "0905550118");
        w.shift(an, w.p1, MONDAY, "08:30", "11:30");
        w.shift(binh, w.p2, MONDAY, "08:30", "11:30");
        w.clock.at(MONDAY, "08:31");
    }

    private void pay(String appointment, PaymentPart... parts) {
        w.billing.pay(w.desk, w.billing.invoiceOfAppointment(w.desk, appointment).invoice().id(), List.of(parts), Ids.next());
    }

    @Test
    @DisplayName("QT-21, DG-01: một đánh giá mỗi ca, sửa trong 24 giờ, viết trong 30 ngày, tên rút gọn")
    void review() {
        String waiting = w.reception.walkIn(w.desk, new vn.songtu.clinic.application.reception.in.ReceptionUseCases.WalkIn(w.selfProfile(ha), w.khamNoi, an.id(), null, null, false), Ids.next()).appointmentId();
        refused("NOT_COMPLETED", () -> w.reviews.write(ha, waiting, 5, null));
        w.reception.leave(w.desk, w.db.sql("SELECT id FROM queue_tickets").one(String.class).orElseThrow(), "Có việc gấp");
        String a = w.finished(binh, w.selfProfile(ha));
        assertTrue(w.reviews.mine(ha, a).open());
        assertNull(w.catalog.doctor(binh.id()).rating());
        refused("INVALID", () -> w.reviews.write(ha, a, 6, null));
        refused("NOT_FOUND", () -> w.reviews.write(w.patient("Lê Minh", "0905550119"), a, 1, null));
        w.reviews.write(ha, a, 4, "Khám kỹ");
        w.clock.plus(Duration.ofHours(23));
        w.reviews.write(ha, a, 5, "Khám rất kỹ");
        assertEquals(1, w.count("SELECT COUNT(*) FROM reviews"));
        var shown = w.reviews.ofDoctor(binh.id(), 0, 10).items().getFirst();
        assertEquals("Khám rất kỹ", shown.comment());
        assertNotEquals("Nguyễn Thu Hà", shown.author());
        w.clock.plus(Duration.ofHours(1));
        refused("REVIEW_CLOSED", () -> w.reviews.write(ha, a, 1, null));
    }

    @Test
    @DisplayName("QT-21: quá 30 ngày thì không viết được nữa")
    void lateReview() {
        String a = w.finished(an, w.selfProfile(ha));
        w.clock.plus(Duration.ofDays(30));
        assertFalse(w.reviews.mine(ha, a).open());
        refused("REVIEW_CLOSED", () -> w.reviews.write(ha, a, 5, null));
    }

    @Test
    @DisplayName("QT-21: ẩn nội dung phải có lý do, nhưng sao vẫn tính vào trung bình")
    void hiddenReviewStillCounts() {
        String first = w.finished(an, w.selfProfile(ha));
        w.reviews.write(ha, first, 1, "Lời lẽ xúc phạm");
        String second = w.finished(an, w.selfProfile(ha));
        w.reviews.write(ha, second, 4, null);
        String id = w.reviews.all(w.admin, 1, 0, 10).items().getFirst().id();
        refused("INVALID", () -> w.reviews.hide(w.admin, id, "  "));
        refused("FORBIDDEN", () -> w.reviews.hide(w.desk, id, "x"));
        w.reviews.hide(w.admin, id, "Xúc phạm nhân viên");
        assertEquals(1, w.reviews.ofDoctor(an.id(), 0, 10).total());
        assertEquals(2.5, w.catalog.doctor(an.id()).rating());
        assertEquals(2, w.catalog.doctor(an.id()).reviewCount());
        w.reviews.hide(w.admin, id, null);
        assertEquals(2, w.reviews.ofDoctor(an.id(), 0, 10).total());
    }

    @Test
    @DisplayName("QT-A3, SRS 8.2 mục 1: doanh thu khớp ca thu ngân và phiếu thu, tính theo lúc thu")
    void revenueMatchesCashShift() {
        w.billing.openShift(w.desk, 100_000);
        String a = w.finished(an, w.selfProfile(ha));
        String b = w.finished(binh, w.walkInProfile("Lê Minh", 40));
        String c = w.finished(binh, w.walkInProfile("Trần Lan", 30));
        pay(a, new PaymentPart(Method.CASH, 120_000, null), new PaymentPart(Method.TRANSFER, 80_000, "FT0001"));
        pay(b, new PaymentPart(Method.CASH, 200_000, null));
        String invoice = w.billing.invoiceOfAppointment(w.desk, b).invoice().id();
        var refund = w.billing.request(w.desk, invoice, RequestKind.REFUND, 50_000, "Thu nhầm");
        w.billing.decide(w.admin, refund.id(), true, null);
        w.billing.executeRefund(w.desk, refund.id(), Method.CASH, null);
        var today = w.reports.revenue(w.admin, MONDAY, MONDAY, Grouping.DAY);
        var shift = w.billing.currentShift(w.desk);
        assertEquals(350_000, today.sum().net());
        assertEquals(shift.cashIn(), today.sum().cash());
        assertEquals(shift.transferIn(), today.sum().transfer());
        assertEquals(shift.cashOut() + shift.transferOut(), today.sum().refunded());
        assertEquals(w.count("SELECT SUM(paid - refunded) FROM invoices"), today.sum().net());
        assertEquals(200_000, today.unpaid());
        assertEquals(2, today.doctors().size());
        assertEquals(350_000, today.services().getFirst().net());

        // Phiếu của thứ hai thu vào 0:30 sáng thứ ba thì tính cho thứ ba.
        w.billing.closeShift(w.desk, new CloseShift(shift.expectedCash(), null, "Còn phiếu chị Lan"));
        w.clock.at(MONDAY.plusDays(1), "00:30");
        w.billing.openShift(w.desk, 0);
        pay(c, new PaymentPart(Method.CASH, 200_000, null));
        assertEquals(350_000, w.reports.revenue(w.admin, MONDAY, MONDAY, Grouping.DAY).sum().net());
        var week = w.reports.revenue(w.admin, MONDAY, MONDAY.plusDays(6), Grouping.DAY);
        assertEquals(7, week.periods().size());
        assertEquals(200_000, week.periods().get(1).net());
        assertEquals(550_000, w.reports.revenue(w.admin, MONDAY, MONDAY.plusDays(6), Grouping.MONTH).periods().getFirst().net());
        refused("FORBIDDEN", () -> w.reports.revenue(w.desk, MONDAY, MONDAY, Grouping.DAY));
        refused("INVALID", () -> w.reports.revenue(w.admin, MONDAY, MONDAY.minusDays(1), Grouping.DAY));
    }

    @Test
    @DisplayName("QT-A3: lượt khám, tỷ lệ hủy và vắng; bác sĩ chỉ thấy số của mình")
    void visits() {
        w.finished(an, w.selfProfile(ha));
        var tuesday = MONDAY.plusDays(1);
        w.shift(an, w.p1, tuesday, "08:00", "11:00");
        w.shift(binh, w.p2, tuesday, "08:00", "11:00");
        var t1 = w.book(ha, an, tuesday, "08:00");
        w.booking.cancelMine(ha, t1.appointment().id(), "Bận");
        w.book(ha, binh, tuesday, "09:00");
        w.db.sql("UPDATE appointments SET status = 'NO_SHOW' WHERE status = 'CONFIRMED'").update();
        var all = w.reports.visits(w.admin, MONDAY, tuesday, Grouping.DAY);
        assertEquals(3, all.sum().total());
        assertEquals(1, all.sum().completed());
        assertEquals(1, all.sum().cancelledByPatient());
        assertEquals(0, all.sum().cancelledByClinic());
        assertEquals(1, all.sum().walkIn());
        assertEquals(33.3, all.cancelRate());
        assertEquals(50.0, all.noShowRate());
        assertEquals(List.of(1L, 2L), all.periods().stream().map(p -> p.total()).toList());
        assertEquals(1, w.reports.visits(binh.actor(), MONDAY, tuesday, Grouping.WEEK).sum().total());
        refused("FORBIDDEN", () -> w.reports.visits(ha, MONDAY, tuesday, Grouping.DAY));
    }

    @Test
    @DisplayName("QT-A4: chủ phòng khám tra nhật ký theo người, việc, đối tượng")
    void auditLog() {
        var s = w.billing.openShift(w.desk, 0);
        var byAction = w.reports.auditLog(w.admin, new AuditFilter(MONDAY, MONDAY, "CASH_SHIFT_OPENED", null, null, "Thảo"), 0, 10);
        assertEquals(1, byAction.total());
        assertEquals("Lê Thảo", byAction.items().getFirst().actorName());
        assertEquals(1, w.reports.auditLog(w.admin, new AuditFilter(null, null, null, "cash_shift", s.id(), null), 0, 10).total());
        refused("FORBIDDEN", () -> w.reports.auditLog(w.desk, new AuditFilter(null, null, null, null, null, null), 0, 10));
    }
}
