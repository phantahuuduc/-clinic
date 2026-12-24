package vn.songtu.clinic.persistence;

import static org.junit.jupiter.api.Assertions.*;
import static vn.songtu.clinic.persistence.World.MONDAY;
import static vn.songtu.clinic.persistence.World.refused;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.songtu.clinic.application.billing.in.BillingUseCases.CloseShift;
import vn.songtu.clinic.application.billing.in.BillingUseCases.PaymentPart;
import vn.songtu.clinic.application.billing.in.BillingViews.*;
import vn.songtu.clinic.application.clinical.in.ClinicalViews.Notes;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.domain.billing.InvoiceStatus;
import vn.songtu.clinic.domain.clinical.OrderStatus;
import vn.songtu.clinic.domain.shared.BusinessException;
import vn.songtu.clinic.domain.shared.Ids;

class BillingIT {

    private World w;
    private World.Doctor an;
    private Actor ha;

    @BeforeEach
    void start() {
        w = new World();
        an = w.doctor("Đỗ Văn An");
        ha = w.patient("Nguyễn Thu Hà", "0905550118");
        w.shift(an, w.p1, MONDAY, "08:30", "11:30");
        w.clock.at(MONDAY, "08:31");
    }

    private InvoiceDetail of(String appointment) { return w.billing.invoiceOfAppointment(w.desk, appointment); }

    /** Khám xong, thêm siêu âm nếu cần; trả về phiếu thu đã chốt. */
    private InvoiceDetail visit(String patient, String service, OrderStatus extra) {
        String a = w.inRoom(an, patient, service, null, null);
        var e = w.clinical.byAppointment(an.actor(), a);
        if (extra != null) e = w.clinical.addOrder(an.actor(), e.id(), w.sieuAm);
        for (var o : e.orders()) e = w.clinical.setOrderStatus(an.actor(), e.id(), o.id(), extra == null ? OrderStatus.DONE : extra);
        e = w.clinical.saveNotes(an.actor(), e.id(), e.version(), new Notes(null, null, null, "Khỏe", null, null, null, null));
        w.clinical.complete(an.actor(), e.id(), e.version());
        return of(a);
    }

    private InvoiceDetail visit() { return visit(w.selfProfile(ha), w.khamNoi, null); }

    private static PaymentPart cash(long amount) { return new PaymentPart(Method.CASH, amount, null); }

    private static PaymentPart transfer(long amount, String ref) { return new PaymentPart(Method.TRANSFER, amount, ref); }

    private InvoiceDetail pay(String id, PaymentPart... parts) { return w.billing.pay(w.desk, id, List.of(parts), Ids.next()); }

    @Test
    @DisplayName("QT-16, TP-01: nháp khi tiếp đón, đổi theo chỉ định, chỉ tính phần đã thực hiện khi chốt")
    void draftFollowsOrders() {
        String a = w.inRoom(an, w.selfProfile(ha), w.khamNoi, null, null);
        assertEquals(InvoiceStatus.DRAFT, of(a).invoice().status());
        assertEquals(200_000, of(a).invoice().total());
        var e = w.clinical.byAppointment(an.actor(), a);
        w.clinical.addOrder(an.actor(), e.id(), w.sieuAm);
        e = w.clinical.addOrder(an.actor(), e.id(), w.sieuAm);
        assertEquals(640_000, of(a).invoice().total());
        w.clinical.setOrderStatus(an.actor(), e.id(), e.orders().get(0).id(), OrderStatus.NOT_DONE);
        w.clinical.setOrderStatus(an.actor(), e.id(), e.orders().get(1).id(), OrderStatus.RESULT_LATER);
        w.billing.openShift(w.desk, 0);
        refused("NOT_PAYABLE", () -> pay(of(a).invoice().id(), cash(1)));
        e = w.clinical.saveNotes(an.actor(), e.id(), e.version(), new Notes(null, null, null, "Khỏe", null, null, null, null));
        w.clinical.complete(an.actor(), e.id(), e.version());
        assertEquals(InvoiceStatus.ISSUED, of(a).invoice().status());
        assertEquals(420_000, of(a).remaining());
        assertEquals(2, of(a).lines().size());
        assertEquals("PT27000001", of(a).invoice().code());
        assertTrue(of(a).vietQr().contains("5406420000"));
    }

    @Test
    @DisplayName("QT-16: dịch vụ trong gói hiện 0đ kèm chữ “trong gói”")
    void packageLines() {
        var i = visit(w.selfProfile(ha), w.goi, null);
        assertEquals(900_000, i.invoice().total());
        assertEquals(new Line("Siêu âm bụng (trong gói)", 0), i.lines().get(1));
    }

    @Test
    @DisplayName("QT-17, TP-02, SRS 8.2 mục 1: thu kết hợp tiền mặt và chuyển khoản, đủ thì mới Đã thu")
    void combinedPayment() {
        var i = visit(w.selfProfile(ha), w.khamNoi, OrderStatus.DONE);
        refused("NO_CASH_SHIFT", () -> pay(i.invoice().id(), cash(1)));
        w.billing.openShift(w.desk, 500_000);
        refused("INVALID", () -> pay(i.invoice().id(), transfer(100_000, " ")));
        refused("INVALID", () -> pay(i.invoice().id(), cash(0)));
        refused("OVERPAID", () -> pay(i.invoice().id(), cash(420_001)));
        assertEquals(InvoiceStatus.PARTIAL, pay(i.invoice().id(), cash(20_000)).invoice().status());
        var done = pay(i.invoice().id(), cash(200_000), transfer(200_000, "ft 2700 111"));
        assertEquals(InvoiceStatus.PAID, done.invoice().status());
        assertNull(done.vietQr());
        assertEquals("FT2700111", done.payments().getLast().bankRef());
        refused("NOT_PAYABLE", () -> pay(i.invoice().id(), cash(1)));
        var s = w.billing.currentShift(w.desk);
        assertEquals(720_000, s.expectedCash());
        assertEquals(200_000, s.transferIn());
    }

    @Test
    @DisplayName("QT-17: mã giao dịch dùng lại bị chặn và không để lại khoản thu dở dang")
    void duplicateReference() {
        w.billing.openShift(w.desk, 0);
        var a = visit();
        pay(a.invoice().id(), transfer(200_000, "FT1234"));
        var b = visit(w.walkInProfile("Lê Minh", 40), w.khamNoi, null);
        refused("DUPLICATE_REF", () -> pay(b.invoice().id(), cash(50_000), transfer(150_000, "ft1234")));
        assertEquals(0, w.billing.invoice(w.desk, b.invoice().id()).invoice().paid());
        assertEquals(1, w.count("SELECT COUNT(*) FROM payments"));
    }

    @Test
    @DisplayName("QT-17: 8 lần bấm thu cùng lúc không thu quá số phải trả; cùng khóa chống lặp chỉ thu một lần")
    void concurrentPayments() throws Exception {
        w.billing.openShift(w.desk, 0);
        var i = visit();
        try (var pool = Executors.newFixedThreadPool(8)) {
            List<Callable<Boolean>> jobs = java.util.Collections.nCopies(8, () -> {
                try {
                    pay(i.invoice().id(), cash(150_000));
                    return true;
                } catch (BusinessException e) {
                    return false;
                }
            });
            int ok = 0;
            for (var f : pool.invokeAll(jobs)) if (f.get()) ok++;
            assertEquals(1, ok);
        }
        w.billing.pay(w.desk, i.invoice().id(), List.of(cash(10_000)), "k");
        w.billing.pay(w.desk, i.invoice().id(), List.of(cash(10_000)), "k");
        assertEquals(160_000, w.billing.invoice(w.desk, i.invoice().id()).invoice().paid());
    }

    @Test
    @DisplayName("QT-18, TP-04, SRS 8.2 mục 8: mỗi người một ca; lệch phải giải trình; còn phiếu chưa thu phải bàn giao; ca đóng rồi không thu được")
    void cashShift() {
        w.billing.openShift(w.desk, 500_000);
        refused("SHIFT_OPEN", () -> w.billing.openShift(w.desk, 0));
        var i = visit();
        pay(i.invoice().id(), cash(150_000));
        refused("INVALID", () -> w.billing.closeShift(w.desk, new CloseShift(600_000, null, "Phiếu của chị Hà còn 50.000đ")));
        refused("INVALID", () -> w.billing.closeShift(w.desk, new CloseShift(650_000, null, null)));
        var closed = w.billing.closeShift(w.desk, new CloseShift(600_000, "Thối nhầm 50.000đ", "Phiếu của chị Hà còn 50.000đ"));
        assertEquals(650_000, closed.expectedCash());
        assertNull(w.billing.currentShift(w.desk));
        refused("NO_CASH_SHIFT", () -> pay(i.invoice().id(), cash(50_000)));
        Actor other = w.user(Role.RECEPTIONIST, "Mai");
        assertEquals(0, w.billing.shifts(other, MONDAY, MONDAY).size());
        assertEquals(1, w.billing.shifts(w.admin, MONDAY, MONDAY).size());
    }

    @Test
    @DisplayName("QT-19b: còn nợ hiện khi khách quay lại, đơn thuốc vẫn in được")
    void debt() {
        w.billing.openShift(w.desk, 0);
        var i = visit();
        pay(i.invoice().id(), cash(150_000));
        w.shift(an, w.p1, MONDAY.plusDays(7), "08:00", "10:00");
        String next = w.booking.bookByPhone(w.desk, new vn.songtu.clinic.application.booking.in.BookingUseCases.Book(w.selfProfile(ha), w.khamNoi, an.id(),
            World.at(MONDAY.plusDays(7), "08:00"), null, 200_000L, null), Ids.next()).code();
        assertEquals(50_000, w.reception.lookup(w.desk, null, next).getFirst().debt());
    }

    @Test
    @DisplayName("QT-19, QT-19c, TP-05: giảm giá phải duyệt; giảm hết thì phiếu thành Đã thu")
    void discount() {
        var i = visit();
        String id = i.invoice().id();
        refused("TOO_MUCH", () -> w.billing.request(w.desk, id, RequestKind.DISCOUNT, 200_001, "Người nhà"));
        var r = w.billing.request(w.desk, id, RequestKind.DISCOUNT, 50_000, "Khách quen");
        refused("REQUEST_PENDING", () -> w.billing.request(w.desk, id, RequestKind.DISCOUNT, 10_000, "Thêm"));
        assertEquals(200_000, w.billing.invoice(w.desk, id).remaining(), "chưa duyệt thì chưa giảm");
        refused("FORBIDDEN", () -> w.billing.decide(w.desk, r.id(), true, null));
        w.billing.decide(w.admin, r.id(), true, null);
        assertEquals(150_000, w.billing.invoice(w.desk, id).remaining());
        refused("ALREADY_DECIDED", () -> w.billing.decide(w.admin, r.id(), false, "Đổi ý"));
        w.billing.decide(w.admin, w.billing.request(w.desk, id, RequestKind.DISCOUNT, 150_000, "Miễn phí").id(), true, null);
        assertEquals(InvoiceStatus.PAID, w.billing.invoice(w.desk, id).invoice().status());
    }

    @Test
    @DisplayName("QT-17b: dịch vụ 0đ chốt là Đã thu, không cần giao dịch")
    void freeVisit() {
        String free = w.service("Tư vấn miễn phí", w.noi, vn.songtu.clinic.application.catalog.in.CatalogViews.ServiceKind.EXAM, 0, 30);
        World.Doctor binh = w.doctor("Lê Thị Bình", new vn.songtu.clinic.application.catalog.in.CatalogViews.ServicePrice(free, null));
        w.shift(binh, w.p2, MONDAY, "09:00", "10:00");
        an = binh;
        assertEquals(InvoiceStatus.PAID, visit(w.selfProfile(ha), free, null).invoice().status());
        assertEquals(0, w.count("SELECT COUNT(*) FROM payments"));
    }

    @Test
    @DisplayName("QT-19, QT-19c, TP-05: hoàn tiền phải duyệt, chỉ ghi sổ khi chi trong ca đang mở, không vượt số đã thu")
    void refund() {
        w.billing.openShift(w.desk, 0);
        String id = visit().invoice().id();
        refused("NOT_REFUNDABLE", () -> w.billing.request(w.desk, id, RequestKind.REFUND, 1, "x"));
        pay(id, cash(200_000));
        var r = w.billing.request(w.desk, id, RequestKind.REFUND, 150_000, "Thu nhầm dịch vụ");
        refused("NOT_APPROVED", () -> w.billing.executeRefund(w.desk, r.id(), Method.CASH, null));
        refused("INVALID", () -> w.billing.decide(w.admin, r.id(), false, " "));
        w.billing.decide(w.admin, r.id(), true, null);
        assertEquals(200_000, w.billing.currentShift(w.desk).expectedCash(), "duyệt chưa làm tiền rời két");
        refused("TOO_MUCH", () -> w.billing.request(w.desk, id, RequestKind.REFUND, 50_001, "Thêm"));
        assertEquals(RequestStatus.EXECUTED, w.billing.executeRefund(w.desk, r.id(), Method.CASH, null).status());
        refused("NOT_APPROVED", () -> w.billing.executeRefund(w.desk, r.id(), Method.CASH, null));
        assertEquals(50_000, w.billing.currentShift(w.desk).expectedCash());
        assertEquals(150_000, w.billing.invoice(w.desk, id).invoice().refunded());
        w.billing.decide(w.admin, w.billing.request(w.desk, id, RequestKind.REFUND, 50_000, "Hoàn nốt").id(), true, null);
        w.billing.closeShift(w.desk, new CloseShift(50_000, null, null));
        w.billing.openShift(w.desk, 10_000);
        String second = w.billing.requests(w.desk, RequestStatus.APPROVED).getFirst().id();
        refused("NOT_ENOUGH_CASH", () -> w.billing.executeRefund(w.desk, second, Method.CASH, null));
        w.billing.executeRefund(w.desk, second, Method.TRANSFER, "FTHOAN01");
        assertEquals(10_000, w.billing.currentShift(w.desk).expectedCash());
    }

    @Test
    @DisplayName("TP-03: biên lai đánh số tăng dần theo năm, in lại ghi Bản sao")
    void receipts() {
        w.billing.openShift(w.desk, 0);
        String a = visit().invoice().id();
        refused("NOTHING_PAID", () -> w.billing.receipt(w.desk, a));
        pay(a, cash(200_000));
        w.billing.receipt(w.desk, a);
        assertEquals("2027-000001", w.receipt.number());
        assertFalse(w.receipt.copy());
        w.billing.receipt(w.desk, a);
        assertTrue(w.receipt.copy());
        assertEquals("2027-000001", w.receipt.number());
        String b = visit(w.walkInProfile("Lê Minh", 40), w.khamNoi, null).invoice().id();
        pay(b, cash(200_000));
        w.billing.receipt(w.desk, b);
        assertEquals("2027-000002", w.receipt.number());
    }

    @Test
    @DisplayName("SRS 3.2: khách bỏ về thì phiếu thu nháp bị hủy, yêu cầu giảm đang chờ cũng đóng")
    void abandonedVisitVoidsInvoice() {
        var q = w.reception.walkIn(w.desk, new vn.songtu.clinic.application.reception.in.ReceptionUseCases.WalkIn(w.selfProfile(ha), w.khamNoi, null, null, null, false), Ids.next());
        String id = of(q.appointmentId()).invoice().id();
        w.billing.request(w.desk, id, RequestKind.DISCOUNT, 10_000, "Khách quen");
        w.reception.leave(w.desk, q.id(), "Có việc gấp");
        assertEquals(InvoiceStatus.VOID, w.billing.invoice(w.desk, id).invoice().status());
        assertEquals(0, w.billing.requests(w.admin, RequestStatus.PENDING).size());
    }

    @Test
    @DisplayName("TK-04: bệnh nhân chỉ xem phiếu thu của mình; bác sĩ không vào được phần thu phí")
    void access() {
        var i = visit();
        assertEquals(200_000, w.billing.invoiceOfAppointment(ha, i.invoice().appointmentId()).remaining());
        Actor minh = w.patient("Lê Minh", "0905550119");
        refused("NOT_FOUND", () -> w.billing.invoiceOfAppointment(minh, i.invoice().appointmentId()));
        refused("FORBIDDEN", () -> w.billing.invoice(an.actor(), i.invoice().id()));
        assertEquals(1, w.billing.invoices(w.desk, InvoiceStatus.ISSUED, MONDAY, MONDAY, "thu ha", 0, 20).total());
        assertEquals(1, w.billing.invoices(w.desk, null, null, null, "pt27000001", 0, 20).total());
    }
}
