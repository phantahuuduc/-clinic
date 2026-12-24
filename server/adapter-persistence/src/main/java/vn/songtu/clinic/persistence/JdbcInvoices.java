package vn.songtu.clinic.persistence;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import vn.songtu.clinic.application.billing.in.BillingViews.*;
import vn.songtu.clinic.application.billing.out.InvoiceStore;
import vn.songtu.clinic.application.shared.Page;
import vn.songtu.clinic.domain.billing.InvoiceStatus;
import vn.songtu.clinic.domain.shared.Ids;
import vn.songtu.clinic.domain.shared.Text;
import vn.songtu.clinic.domain.shared.VnTime;

public final class JdbcInvoices implements InvoiceStore {

    private static final String SUMMARY = """
        SELECT i.id, i.code, i.status, i.appointment_id, a.code AS appointment_code, i.patient_id, p.full_name AS patient_name, p.phone AS patient_phone,
               u.full_name AS doctor_name, s.name AS service_name, i.subtotal, i.discount, i.total, i.paid, i.refunded, i.created_at, i.issued_at
          FROM invoices i JOIN appointments a ON a.id = i.appointment_id JOIN patients p ON p.id = i.patient_id JOIN doctors d ON d.id = a.doctor_id
          JOIN users u ON u.id = d.user_id JOIN services s ON s.id = a.service_id""";

    private static final String REQUEST = """
        SELECT r.id, r.invoice_id, i.code AS invoice_code, p.full_name AS patient_name, r.kind, r.amount, r.reason, r.status, a.full_name AS requested_by_name,
               r.requested_at, b.full_name AS decided_by_name, r.decided_at, r.decision_note
          FROM approval_requests r JOIN invoices i ON i.id = r.invoice_id JOIN patients p ON p.id = i.patient_id JOIN users a ON a.id = r.requested_by
          LEFT JOIN users b ON b.id = r.decided_by""";

    /** Tiền mặt phải có = đầu ca + thu − hoàn; ca đã đóng thì dùng số đã chốt. */
    private static final String SHIFT = """
        SELECT x.*, COALESCE(x.frozen, x.opening_cash + x.cash_in - x.cash_out) AS expected_cash,
               (SELECT COUNT(*) FROM invoices i WHERE i.status IN ('ISSUED', 'PARTIAL') AND i.issued_at >= x.opened_at AND i.issued_at < COALESCE(x.closed_at, '2999-01-01')) AS unpaid_invoices
          FROM (SELECT c.id, u.full_name AS cashier_name, c.opened_at, c.opening_cash, c.closed_at, c.expected_cash AS frozen, c.counted_cash, c.diff_reason, c.handover_note,
                       COALESCE(SUM(IF(p.kind = 'PAY' AND p.method = 'CASH', p.amount, 0)), 0) AS cash_in, COALESCE(SUM(IF(p.kind = 'REFUND' AND p.method = 'CASH', p.amount, 0)), 0) AS cash_out,
                       COALESCE(SUM(IF(p.kind = 'PAY' AND p.method = 'TRANSFER', p.amount, 0)), 0) AS transfer_in, COALESCE(SUM(IF(p.kind = 'REFUND' AND p.method = 'TRANSFER', p.amount, 0)), 0) AS transfer_out
                  FROM cashier_shifts c JOIN users u ON u.id = c.user_id LEFT JOIN payments p ON p.cashier_shift_id = c.id WHERE %s GROUP BY c.id) x ORDER BY x.opened_at DESC""";

    private final Db db;

    public JdbcInvoices(Db db) { this.db = db; }

    @Override
    public void insert(Invoice i, Instant now) {
        db.insert("invoices", "id", i.id(), "appointment_id", i.appointmentId(), "patient_id", i.patientId(), "code", i.code(), "status", i.status(), "created_at", now);
    }

    @Override
    public Optional<Invoice> lock(String id) { return db.sql("SELECT * FROM invoices WHERE id = :id FOR UPDATE").p("id", id).one(Invoice.class); }

    @Override
    public Optional<Invoice> lockByAppointment(String id) { return db.sql("SELECT * FROM invoices WHERE appointment_id = :id FOR UPDATE").p("id", id).one(Invoice.class); }

    @Override
    public Optional<String> idByAppointment(String id) { return db.sql("SELECT id FROM invoices WHERE appointment_id = :id").p("id", id).one(String.class); }

    @Override
    public void replaceLines(String invoiceId, List<NewLine> lines) {
        db.sql("DELETE FROM invoice_lines WHERE invoice_id = :id").p("id", invoiceId).update();
        lines.forEach(l -> db.insert("invoice_lines", "id", Ids.next(), "invoice_id", invoiceId, "order_id", l.orderId(), "name", l.name(), "amount", l.amount()));
    }

    @Override
    public void updateTotals(String id, long subtotal, long discount, long total) {
        db.sql("UPDATE invoices SET subtotal = :s, discount = :d, total = :t WHERE id = :id").p("s", subtotal).p("d", discount).p("t", total).p("id", id).update();
    }

    @Override
    public void updateStatus(String id, InvoiceStatus status, Instant issuedAt) {
        db.sql("UPDATE invoices SET status = :s, issued_at = COALESCE(:at, issued_at) WHERE id = :id").p("s", status).p("at", issuedAt).p("id", id).update();
    }

    @Override
    public void updatePaid(String id, long paid, long refunded, InvoiceStatus status) {
        db.sql("UPDATE invoices SET paid = :p, refunded = :r, status = :s WHERE id = :id").p("p", paid).p("r", refunded).p("s", status).p("id", id).update();
    }

    @Override
    public Optional<InvoiceSummary> summary(String id) { return db.sql(SUMMARY + " WHERE i.id = :id").p("id", id).one(InvoiceSummary.class); }

    @Override
    public Page<InvoiceSummary> search(InvoiceStatus status, LocalDate from, LocalDate to, String q, int page, int size) {
        String text = q == null ? "" : q;
        String where = " WHERE i.created_at >= :from AND i.created_at < :to AND (:s IS NULL OR i.status = :s) AND (:q = '' OR i.code = :code OR a.code = :code OR p.phone = :phone OR p.search_name LIKE :name)";
        Db.Query list = db.sql(SUMMARY + where + " ORDER BY FIELD(i.status, 'ISSUED', 'PARTIAL', 'DRAFT', 'PAID', 'VOID'), i.issued_at, i.id LIMIT :n OFFSET :skip").p("n", size).p("skip", page * size);
        Db.Query count = db.sql("SELECT COUNT(*) FROM invoices i JOIN appointments a ON a.id = i.appointment_id JOIN patients p ON p.id = i.patient_id" + where);
        for (Db.Query one : List.of(list, count)) {
            one.p("from", from == null ? Instant.EPOCH : VnTime.startOf(from)).p("to", VnTime.startOf(to == null ? LocalDate.of(2999, 1, 1) : to.plusDays(1))).p("s", status)
                .p("q", text).p("code", text.toUpperCase()).p("phone", Text.phone(text)).p("name", "%" + Text.searchable(text).replaceAll("[%_\\\\]", "") + "%");
        }
        return new Page<>(list.list(InvoiceSummary.class), page, size, count.count());
    }

    @Override
    public List<Line> lines(String id) { return db.sql("SELECT name, amount FROM invoice_lines WHERE invoice_id = :id ORDER BY id").p("id", id).list(Line.class); }

    @Override
    public List<Payment> payments(String id) {
        return db.sql("""
                SELECT p.id, p.kind, p.method, p.amount, p.bank_ref, p.reason, p.at, u.full_name AS cashier_name
                  FROM payments p JOIN cashier_shifts c ON c.id = p.cashier_shift_id JOIN users u ON u.id = c.user_id WHERE p.invoice_id = :id ORDER BY p.id""").p("id", id).list(Payment.class);
    }

    @Override
    public boolean refTaken(String ref) { return db.sql("SELECT 1 FROM payments WHERE bank_ref = :r").p("r", ref).exists(); }

    @Override
    public void addPayment(String id, String invoiceId, String shiftId, PaymentKind kind, Method method, long amount, String ref, String reason, Instant at) {
        db.insert("payments", "id", id, "invoice_id", invoiceId, "cashier_shift_id", shiftId, "kind", kind, "method", method, "amount", amount, "bank_ref", ref, "reason", reason, "at", at);
    }

    @Override
    public long debt(String patientId, String except) {
        return db.sql("SELECT COALESCE(SUM(total - paid), 0) FROM invoices WHERE patient_id = :p AND appointment_id <> :x AND status IN ('ISSUED', 'PARTIAL')").p("p", patientId).p("x", except).count();
    }

    @Override
    public boolean openShift(String id, String userId, long opening, Instant at) {
        return db.sql("INSERT IGNORE INTO cashier_shifts (id, user_id, opened_at, opening_cash) VALUES (:id, :u, :at, :o)").p("id", id).p("u", userId).p("at", at).p("o", opening).update() == 1;
    }

    @Override
    public Optional<Shift> lockOpenShift(String userId) { return db.sql("SELECT * FROM cashier_shifts WHERE open_user_id = :u FOR UPDATE").p("u", userId).one(Shift.class); }

    @Override
    public Optional<String> openShiftId(String userId) { return db.sql("SELECT id FROM cashier_shifts WHERE open_user_id = :u").p("u", userId).one(String.class); }

    @Override
    public Optional<CashShift> shiftView(String id) { return db.sql(SHIFT.formatted("c.id = :id")).p("id", id).one(CashShift.class); }

    @Override
    public List<CashShift> shifts(Instant from, Instant to, String userId) {
        return db.sql(SHIFT.formatted("c.opened_at >= :from AND c.opened_at < :to AND (:u IS NULL OR c.user_id = :u)")).p("from", from).p("to", to).p("u", userId).list(CashShift.class);
    }

    @Override
    public void closeShift(String id, Instant at, long expected, long counted, String diff, String note) {
        db.sql("UPDATE cashier_shifts SET closed_at = :at, expected_cash = :e, counted_cash = :c, diff_reason = :d, handover_note = :n WHERE id = :id AND closed_at IS NULL")
            .p("at", at).p("e", expected).p("c", counted).p("d", diff).p("n", note).p("id", id).update();
    }

    @Override
    public Optional<String> receiptNumber(String invoiceId) { return db.sql("SELECT number FROM receipts WHERE invoice_id = :id").p("id", invoiceId).one(String.class); }

    @Override
    public void createReceipt(String invoiceId, String number) { db.insert("receipts", "invoice_id", invoiceId, "number", number); }

    @Override
    public int countPrint(String invoiceId) {
        db.sql("UPDATE receipts SET print_count = print_count + 1 WHERE invoice_id = :id").p("id", invoiceId).update();
        return (int) db.sql("SELECT print_count FROM receipts WHERE invoice_id = :id").p("id", invoiceId).count();
    }

    @Override
    public void insertRequest(String id, String invoiceId, RequestKind kind, long amount, String reason, String by, Instant at) {
        db.insert("approval_requests", "id", id, "invoice_id", invoiceId, "kind", kind, "amount", amount, "reason", reason, "status", "PENDING", "requested_by", by, "requested_at", at);
    }

    @Override
    public Optional<StoredRequest> lockRequest(String id) { return db.sql("SELECT * FROM approval_requests WHERE id = :id FOR UPDATE").p("id", id).one(StoredRequest.class); }

    @Override
    public Optional<Request> request(String id) { return db.sql(REQUEST + " WHERE r.id = :id").p("id", id).one(Request.class); }

    @Override
    public List<Request> requests(RequestStatus status, String invoiceId) {
        return db.sql(REQUEST + " WHERE (:s IS NULL OR r.status = :s) AND (:i IS NULL OR r.invoice_id = :i) ORDER BY r.requested_at DESC LIMIT 200").p("s", status).p("i", invoiceId).list(Request.class);
    }

    @Override
    public void decide(String id, RequestStatus status, String by, String note, Instant at) {
        db.sql("UPDATE approval_requests SET status = :s, decided_by = :by, decision_note = :n, decided_at = :at WHERE id = :id AND status = 'PENDING'")
            .p("s", status).p("by", by).p("n", note).p("at", at).p("id", id).update();
    }

    @Override
    public void executed(String id, String paymentId) {
        db.sql("UPDATE approval_requests SET status = 'EXECUTED', executed_payment_id = :p WHERE id = :id AND status = 'APPROVED'").p("p", paymentId).p("id", id).update();
    }

    @Override
    public long openRefunds(String invoiceId) {
        return db.sql("SELECT COALESCE(SUM(amount), 0) FROM approval_requests WHERE invoice_id = :i AND kind = 'REFUND' AND status IN ('PENDING', 'APPROVED')").p("i", invoiceId).count();
    }

    @Override
    public boolean hasPending(String invoiceId, RequestKind kind) {
        return db.sql("SELECT 1 FROM approval_requests WHERE invoice_id = :i AND kind = :k AND status = 'PENDING' LIMIT 1").p("i", invoiceId).p("k", kind).exists();
    }

    @Override
    public void rejectPending(String invoiceId, String note, Instant at) {
        db.sql("UPDATE approval_requests SET status = 'REJECTED', decision_note = :n, decided_at = :at WHERE invoice_id = :i AND status = 'PENDING'").p("n", note).p("at", at).p("i", invoiceId).update();
    }
}
