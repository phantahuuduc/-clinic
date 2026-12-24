package vn.songtu.clinic.application.billing;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import vn.songtu.clinic.application.billing.in.BillingUseCases;
import vn.songtu.clinic.application.billing.in.BillingViews.*;
import vn.songtu.clinic.application.billing.out.InvoiceStore;
import vn.songtu.clinic.application.billing.out.InvoiceStore.Invoice;
import vn.songtu.clinic.application.billing.out.InvoiceStore.NewLine;
import vn.songtu.clinic.application.billing.out.InvoiceStore.Shift;
import vn.songtu.clinic.application.billing.out.InvoiceStore.StoredRequest;
import vn.songtu.clinic.application.billing.out.ReceiptPrinter;
import vn.songtu.clinic.application.booking.Idempotent;
import vn.songtu.clinic.application.booking.in.AppointmentView;
import vn.songtu.clinic.application.booking.out.AppointmentStore;
import vn.songtu.clinic.application.booking.out.IdempotencyStore;
import vn.songtu.clinic.application.clinic.out.SettingsStore;
import vn.songtu.clinic.application.clinical.in.ClinicalViews.Order;
import vn.songtu.clinic.application.clinical.out.EncounterStore;
import vn.songtu.clinic.application.reception.out.Debts;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Page;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.application.shared.out.AuditTrail;
import vn.songtu.clinic.application.shared.out.Counters;
import vn.songtu.clinic.application.shared.out.UnitOfWork;
import vn.songtu.clinic.application.visit.VisitListener;
import vn.songtu.clinic.domain.billing.Dong;
import vn.songtu.clinic.domain.billing.InvoiceStatus;
import vn.songtu.clinic.domain.billing.VietQr;
import vn.songtu.clinic.domain.clinic.ClinicSettings;
import vn.songtu.clinic.domain.clinical.OrderStatus;
import vn.songtu.clinic.domain.shared.BusinessException;
import vn.songtu.clinic.domain.shared.Checks;
import vn.songtu.clinic.domain.shared.Ids;
import vn.songtu.clinic.domain.shared.Text;
import vn.songtu.clinic.domain.shared.VnTime;

/** Phiếu thu, ca thu ngân, giảm và hoàn. Thứ tự khóa: ca thu ngân, phiếu thu, yêu cầu. */
public final class BillingService implements BillingUseCases, VisitListener, Debts {

    private static final long MAX_CASH = 1_000_000_000;

    private final InvoiceStore store;
    private final AppointmentStore appointments;
    private final EncounterStore encounters;
    private final IdempotencyStore keys;
    private final SettingsStore settings;
    private final ReceiptPrinter printer;
    private final Counters counters;
    private final AuditTrail audit;
    private final UnitOfWork tx;
    private final Clock clock;

    public BillingService(InvoiceStore store, AppointmentStore appointments, EncounterStore encounters, IdempotencyStore keys, SettingsStore settings,
                          ReceiptPrinter printer, Counters counters, AuditTrail audit, UnitOfWork tx, Clock clock) {
        this.store = store;
        this.appointments = appointments;
        this.encounters = encounters;
        this.keys = keys;
        this.settings = settings;
        this.printer = printer;
        this.counters = counters;
        this.audit = audit;
        this.tx = tx;
        this.clock = clock;
    }

    // ---- Theo lượt khám (QT-16)

    @Override
    public void checkedIn(String appointmentId) {
        AppointmentView a = appointments.view(appointmentId).orElseThrow();
        int year = today().getYear();
        String code = "PT" + String.format("%02d", year % 100) + String.format("%06d", counters.next("invoice-" + year));
        store.insert(new Invoice(Ids.next(), appointmentId, a.patientId(), code, InvoiceStatus.DRAFT, 0, 0, 0, 0, 0), clock.instant());
        recompute(appointmentId, false);
    }

    @Override
    public void started(String appointmentId) { recompute(appointmentId, false); }

    @Override
    public void ordersChanged(String appointmentId) { recompute(appointmentId, false); }

    @Override
    public void completed(String appointmentId) {
        Invoice i = recompute(appointmentId, true);
        store.updateStatus(i.id(), InvoiceStatus.of(i.total(), i.paid()), clock.instant());
    }

    @Override
    public void abandoned(String appointmentId) {
        store.lockByAppointment(appointmentId).ifPresent(i -> {
            store.updateStatus(i.id(), InvoiceStatus.VOID, null);
            store.rejectPending(i.id(), "Khách bỏ về", clock.instant());
        });
    }

    /** Phiếu nháp tính cả chỉ định đang chờ; lúc chốt chỉ tính phần đã thực hiện. */
    private Invoice recompute(String appointmentId, boolean performedOnly) {
        Invoice i = store.lockByAppointment(appointmentId).orElseThrow();
        AppointmentView a = appointments.view(appointmentId).orElseThrow();
        List<NewLine> lines = new ArrayList<>();
        lines.add(new NewLine(null, a.serviceName(), a.price()));
        for (Order o : encounters.idByAppointment(appointmentId).map(encounters::orders).orElse(List.of())) {
            if (performedOnly ? o.status().isPerformed() : o.status() != OrderStatus.NOT_DONE) {
                lines.add(new NewLine(o.id(), o.name() + (o.inPackage() ? " (trong gói)" : ""), o.price()));
            }
        }
        long subtotal = lines.stream().mapToLong(NewLine::amount).sum();
        long discount = Math.min(i.discount(), subtotal);
        store.replaceLines(i.id(), lines);
        store.updateTotals(i.id(), subtotal, discount, subtotal - discount);
        return new Invoice(i.id(), i.appointmentId(), i.patientId(), i.code(), i.status(), subtotal, discount, subtotal - discount, i.paid(), i.refunded());
    }

    @Override
    public long owedBy(String patientId, String exceptAppointmentId) { return store.debt(patientId, exceptAppointmentId); }

    // ---- Ca thu ngân (QT-18)

    @Override
    public CashShift openShift(Actor actor, long openingCash) {
        actor.must(Role.RECEPTIONIST);
        new Checks().that(openingCash >= 0 && openingCash <= MAX_CASH, "openingCash", "Tiền đầu ca không hợp lệ.").done();
        return tx.call(() -> {
            String id = Ids.next();
            if (!store.openShift(id, actor.userId(), openingCash, clock.instant())) throw BusinessException.conflict("SHIFT_OPEN", "Bạn đang có một ca thu ngân chưa đóng.");
            audit.record(actor, "CASH_SHIFT_OPENED", "cash_shift", id, Map.of("openingCash", openingCash));
            return store.shiftView(id).orElseThrow();
        });
    }

    @Override
    public CashShift currentShift(Actor actor) {
        return store.openShiftId(actor.must(Role.RECEPTIONIST).userId()).flatMap(store::shiftView).orElse(null);
    }

    @Override
    public CashShift closeShift(Actor actor, CloseShift c) {
        actor.must(Role.RECEPTIONIST);
        return tx.call(() -> {
            Shift s = lockShift(actor);
            CashShift v = store.shiftView(s.id()).orElseThrow();
            long diff = c.countedCash() - v.expectedCash();
            new Checks().that(c.countedCash() >= 0 && c.countedCash() <= MAX_CASH, "countedCash", "Tiền đếm được không hợp lệ.")
                .that(diff == 0 || Text.cleanOrNull(c.diffReason()) != null, "diffReason", "Lệch " + (diff > 0 ? "thừa " : "thiếu ") + Dong.format(Math.abs(diff)) + ". Nhập giải trình.")
                .that(v.unpaidInvoices() == 0 || Text.cleanOrNull(c.handoverNote()) != null, "handoverNote", "Còn " + v.unpaidInvoices() + " phiếu chưa thu. Ghi chú bàn giao cho ca sau.")
                .optional(c.diffReason(), "diffReason", "Giải trình", 300).optional(c.handoverNote(), "handoverNote", "Bàn giao", 300).done();
            store.closeShift(s.id(), clock.instant(), v.expectedCash(), c.countedCash(), Text.cleanOrNull(c.diffReason()), Text.cleanOrNull(c.handoverNote()));
            audit.record(actor, "CASH_SHIFT_CLOSED", "cash_shift", s.id(), Map.of("expected", v.expectedCash(), "counted", c.countedCash()));
            return store.shiftView(s.id()).orElseThrow();
        });
    }

    @Override
    public List<CashShift> shifts(Actor actor, LocalDate from, LocalDate to) {
        actor.must(Role.RECEPTIONIST, Role.ADMIN);
        return store.shifts(VnTime.startOf(from), VnTime.startOf(to.plusDays(1)), actor.role() == Role.ADMIN ? null : actor.userId());
    }

    // ---- Phiếu thu

    @Override
    public Page<InvoiceSummary> invoices(Actor actor, InvoiceStatus status, LocalDate from, LocalDate to, String q, int page, int size) {
        actor.must(Role.RECEPTIONIST, Role.ADMIN);
        return store.search(status, from, to, Text.clean(q), Math.max(0, page), Page.clampSize(size));
    }

    @Override
    public InvoiceDetail invoice(Actor actor, String id) {
        actor.must(Role.RECEPTIONIST, Role.ADMIN);
        return detail(id);
    }

    @Override
    public InvoiceDetail invoiceOfAppointment(Actor actor, String appointmentId) {
        if (actor.must(Role.PATIENT, Role.RECEPTIONIST, Role.ADMIN).role() == Role.PATIENT && !appointments.ownedBy(appointmentId, actor.userId())) {
            throw BusinessException.notFound("phiếu thu");
        }
        return detail(store.idByAppointment(appointmentId).orElseThrow(() -> BusinessException.notFound("phiếu thu")));
    }

    @Override
    public InvoiceDetail pay(Actor actor, String invoiceId, List<PaymentPart> raw, String key) {
        actor.must(Role.RECEPTIONIST);
        List<PaymentPart> parts = checked(raw);
        tx.run(() -> Idempotent.run(keys, actor.userId(), key, invoiceId + parts, clock.instant(), () -> {
            Shift shift = lockShift(actor);
            Invoice i = lockInvoice(invoiceId);
            if (!i.status().isPayable()) {
                throw BusinessException.conflict("NOT_PAYABLE", i.status() == InvoiceStatus.PAID ? "Phiếu này đã thu đủ." : "Phiếu chưa chốt hoặc đã hủy, chưa thu được.", Map.of("status", i.status().name()));
            }
            long remaining = i.total() - i.paid();
            long amount = parts.stream().mapToLong(PaymentPart::amount).sum();
            if (amount > remaining) throw BusinessException.conflict("OVERPAID", "Chỉ còn phải thu " + Dong.format(remaining) + ".", Map.of("remaining", remaining));
            String last = null;
            for (PaymentPart p : parts) {
                last = Ids.next();
                record(last, i.id(), shift.id(), PaymentKind.PAY, p.method(), p.amount(), p.bankRef(), null);
            }
            store.updatePaid(i.id(), i.paid() + amount, i.refunded(), InvoiceStatus.of(i.total(), i.paid() + amount));
            audit.record(actor, "PAYMENT_TAKEN", "invoice", i.id(), Map.of("amount", amount));
            return last;
        }));
        return detail(invoiceId);
    }

    @Override
    public byte[] receipt(Actor actor, String invoiceId) {
        actor.must(Role.RECEPTIONIST);
        return tx.call(() -> {
            Invoice i = lockInvoice(invoiceId);
            if (i.status() != InvoiceStatus.PAID && i.paid() == 0) throw BusinessException.conflict("NOTHING_PAID", "Phiếu chưa thu tiền nên chưa có biên lai.");
            String number = store.receiptNumber(invoiceId).orElseGet(() -> {
                int year = today().getYear();
                String n = year + "-" + String.format("%06d", counters.next("receipt-" + year));
                store.createReceipt(invoiceId, n);
                return n;
            });
            boolean copy = store.countPrint(invoiceId) > 1;
            return printer.print(new ReceiptPrinter.Sheet(settings.load().info(), number, store.summary(invoiceId).orElseThrow(), store.lines(invoiceId), store.payments(invoiceId), copy));
        });
    }

    // ---- Giảm và hoàn (QT-19, QT-19c)

    @Override
    public Request request(Actor actor, String invoiceId, RequestKind kind, long amount, String reason) {
        actor.must(Role.RECEPTIONIST);
        new Checks().that(kind != null, "kind", "Chọn giảm giá hoặc hoàn tiền.").that(amount > 0, "amount", "Số tiền phải lớn hơn 0.").text(reason, "reason", "Lý do", 300).done();
        return tx.call(() -> {
            Invoice i = lockInvoice(invoiceId);
            if (store.hasPending(invoiceId, kind)) throw BusinessException.conflict("REQUEST_PENDING", "Phiếu này đang có một yêu cầu cùng loại chờ duyệt.");
            requireAllowed(i, kind, amount, store.openRefunds(invoiceId));
            String id = Ids.next();
            store.insertRequest(id, invoiceId, kind, amount, Text.clean(reason), actor.userId(), clock.instant());
            audit.record(actor, kind + "_REQUESTED", "invoice", invoiceId, Map.of("amount", amount, "reason", Text.clean(reason)));
            return store.request(id).orElseThrow();
        });
    }

    @Override
    public List<Request> requests(Actor actor, RequestStatus status) {
        actor.must(Role.RECEPTIONIST, Role.ADMIN);
        return store.requests(status, null);
    }

    @Override
    public Request decide(Actor actor, String requestId, boolean approve, String note) {
        actor.must(Role.ADMIN);
        new Checks().that(approve || Text.cleanOrNull(note) != null, "note", "Ghi lý do từ chối.").optional(note, "note", "Ghi chú", 300).done();
        return tx.call(() -> {
            String invoiceId = store.request(requestId).orElseThrow(() -> BusinessException.notFound("yêu cầu")).invoiceId();
            Invoice i = lockInvoice(invoiceId);
            StoredRequest r = store.lockRequest(requestId).orElseThrow();
            if (r.status() != RequestStatus.PENDING) throw BusinessException.conflict("ALREADY_DECIDED", "Yêu cầu này đã được xử lý.");
            if (approve) {
                requireAllowed(i, r.kind(), r.amount(), store.openRefunds(invoiceId) - (r.kind() == RequestKind.REFUND ? r.amount() : 0));
                if (r.kind() == RequestKind.DISCOUNT) {
                    long discount = i.discount() + r.amount();
                    store.updateTotals(i.id(), i.subtotal(), discount, i.subtotal() - discount);
                    if (i.status() != InvoiceStatus.DRAFT) store.updatePaid(i.id(), i.paid(), i.refunded(), InvoiceStatus.of(i.subtotal() - discount, i.paid()));
                }
            }
            store.decide(requestId, approve ? RequestStatus.APPROVED : RequestStatus.REJECTED, actor.userId(), Text.cleanOrNull(note), clock.instant());
            audit.record(actor, r.kind() + (approve ? "_APPROVED" : "_REJECTED"), "invoice", invoiceId, Map.of("amount", r.amount()));
            return store.request(requestId).orElseThrow();
        });
    }

    @Override
    public Request executeRefund(Actor actor, String requestId, Method method, String rawRef) {
        actor.must(Role.RECEPTIONIST);
        String ref = checked(List.of(new PaymentPart(method, 1, rawRef))).getFirst().bankRef();
        return tx.call(() -> {
            Shift shift = lockShift(actor);
            Request view = store.request(requestId).orElseThrow(() -> BusinessException.notFound("yêu cầu"));
            Invoice i = lockInvoice(view.invoiceId());
            StoredRequest r = store.lockRequest(requestId).orElseThrow();
            if (r.kind() != RequestKind.REFUND || r.status() != RequestStatus.APPROVED) throw BusinessException.conflict("NOT_APPROVED", "Yêu cầu này chưa được duyệt hoặc đã chi tiền.");
            if (method == Method.CASH && store.shiftView(shift.id()).orElseThrow().expectedCash() < r.amount()) {
                throw BusinessException.conflict("NOT_ENOUGH_CASH", "Két không đủ tiền mặt để hoàn. Hoàn bằng chuyển khoản hoặc bổ sung tiền.");
            }
            String paymentId = Ids.next();
            record(paymentId, i.id(), shift.id(), PaymentKind.REFUND, method, r.amount(), ref, view.reason());
            store.updatePaid(i.id(), i.paid(), i.refunded() + r.amount(), i.status());
            store.executed(requestId, paymentId);
            audit.record(actor, "REFUND_PAID", "invoice", i.id(), Map.of("amount", r.amount()));
            return store.request(requestId).orElseThrow();
        });
    }

    // ---- Dùng chung

    private static void requireAllowed(Invoice i, RequestKind kind, long amount, long openRefunds) {
        if (kind == RequestKind.DISCOUNT) {
            if (i.status() == InvoiceStatus.PAID || i.status() == InvoiceStatus.VOID) throw BusinessException.conflict("NOT_DISCOUNTABLE", "Phiếu đã thu hoặc đã hủy thì không giảm được. Lập yêu cầu hoàn tiền.");
            long most = i.total() - i.paid();
            if (amount > most) throw BusinessException.invalid("TOO_MUCH", "Chỉ giảm được tối đa " + Dong.format(most) + ".");
        } else {
            if (i.status() != InvoiceStatus.PAID) throw BusinessException.conflict("NOT_REFUNDABLE", "Chỉ hoàn được phiếu đã thu đủ.");
            long most = i.paid() - i.refunded() - openRefunds;
            if (amount > most) throw BusinessException.invalid("TOO_MUCH", "Chỉ hoàn được tối đa " + Dong.format(most) + ".");
        }
    }

    private void record(String id, String invoiceId, String shiftId, PaymentKind kind, Method method, long amount, String ref, String reason) {
        if (ref != null && store.refTaken(ref)) throw BusinessException.conflict("DUPLICATE_REF", "Mã giao dịch " + ref + " đã được dùng cho một lần thu khác.");
        store.addPayment(id, invoiceId, shiftId, kind, method, amount, ref, reason, clock.instant());
    }

    /** QT-17: chuyển khoản phải có mã giao dịch; mã viết hoa, bỏ khoảng trắng để không lách được kiểm tra trùng. */
    private static List<PaymentPart> checked(List<PaymentPart> raw) {
        Checks c = new Checks().that(raw != null && !raw.isEmpty() && raw.size() <= 5, "parts", "Nhập ít nhất một khoản thu.");
        c.done();
        Set<String> refs = new HashSet<>();
        List<PaymentPart> out = new ArrayList<>();
        for (PaymentPart p : raw) {
            String ref = p.bankRef() == null ? null : p.bankRef().replaceAll("\\s", "").toUpperCase(Locale.ROOT);
            c.that(p.method() != null, "method", "Chọn hình thức thu.").that(p.amount() > 0, "amount", "Số tiền phải lớn hơn 0.");
            if (p.method() == Method.TRANSFER) {
                c.that(ref != null && ref.matches("[A-Z0-9.\\-]{4,40}"), "bankRef", "Nhập mã giao dịch ngân hàng, từ 4 đến 40 ký tự.").that(ref == null || refs.add(ref), "bankRef", "Mã giao dịch bị nhập hai lần.");
            }
            out.add(new PaymentPart(p.method(), p.amount(), p.method() == Method.TRANSFER ? ref : null));
        }
        c.done();
        return out;
    }

    private Shift lockShift(Actor actor) {
        return store.lockOpenShift(actor.userId()).orElseThrow(() -> BusinessException.conflict("NO_CASH_SHIFT", "Mở ca thu ngân trước khi thu hoặc hoàn tiền."));
    }

    private Invoice lockInvoice(String id) { return store.lock(id).orElseThrow(() -> BusinessException.notFound("phiếu thu")); }

    private InvoiceDetail detail(String id) {
        InvoiceSummary s = store.summary(id).orElseThrow(() -> BusinessException.notFound("phiếu thu"));
        long remaining = s.status().isPayable() ? s.total() - s.paid() : 0;
        ClinicSettings.Info bank = settings.load().info();
        return new InvoiceDetail(s, store.lines(id), store.payments(id), store.requests(null, id), remaining,
            remaining > 0 ? VietQr.payload(bank.bankBin(), bank.bankAccount(), remaining, s.code()) : null, bank.bankAccount(), bank.bankHolder(), store.debt(s.patientId(), s.appointmentId()));
    }

    private LocalDate today() { return VnTime.date(clock.instant()); }
}
