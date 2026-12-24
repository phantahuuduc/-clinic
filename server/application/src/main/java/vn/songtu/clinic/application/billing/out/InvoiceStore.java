package vn.songtu.clinic.application.billing.out;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import vn.songtu.clinic.application.billing.in.BillingViews.*;
import vn.songtu.clinic.application.shared.Page;
import vn.songtu.clinic.domain.billing.InvoiceStatus;

public interface InvoiceStore {

    record Invoice(String id, String appointmentId, String patientId, String code, InvoiceStatus status, long subtotal, long discount, long total, long paid, long refunded) { }

    record Shift(String id, String userId, Instant openedAt, long openingCash, Instant closedAt) { }

    record StoredRequest(String id, String invoiceId, RequestKind kind, long amount, RequestStatus status) { }

    /** Dòng để ghi. {@code orderId} null là phí dịch vụ đã đặt. */
    record NewLine(String orderId, String name, long amount) { }

    void insert(Invoice invoice, Instant now);

    Optional<Invoice> lock(String id);

    Optional<Invoice> lockByAppointment(String appointmentId);

    Optional<String> idByAppointment(String appointmentId);

    void replaceLines(String invoiceId, List<NewLine> lines);

    void updateTotals(String id, long subtotal, long discount, long total);

    void updateStatus(String id, InvoiceStatus status, Instant issuedAt);

    void updatePaid(String id, long paid, long refunded, InvoiceStatus status);

    Optional<InvoiceSummary> summary(String id);

    Page<InvoiceSummary> search(InvoiceStatus status, LocalDate from, LocalDate to, String q, int page, int size);

    List<Line> lines(String id);

    List<Payment> payments(String id);

    boolean refTaken(String bankRef);

    void addPayment(String id, String invoiceId, String shiftId, PaymentKind kind, Method method, long amount, String bankRef, String reason, Instant at);

    long debt(String patientId, String exceptAppointmentId);

    // Ca thu ngân

    boolean openShift(String id, String userId, long openingCash, Instant at);

    /** Khóa ca đang mở, để không ai thu tiền trong lúc ca đang được đóng. */
    Optional<Shift> lockOpenShift(String userId);

    Optional<CashShift> shiftView(String id);

    Optional<String> openShiftId(String userId);

    List<CashShift> shifts(Instant from, Instant to, String userId);

    void closeShift(String id, Instant at, long expected, long counted, String diffReason, String handoverNote);

    // Biên lai

    /** Số biên lai, nếu đã cấp. */
    Optional<String> receiptNumber(String invoiceId);

    void createReceipt(String invoiceId, String number);

    /** Tăng số lần in và trả về lần thứ mấy. */
    int countPrint(String invoiceId);

    // Yêu cầu giảm, hoàn

    void insertRequest(String id, String invoiceId, RequestKind kind, long amount, String reason, String by, Instant at);

    Optional<StoredRequest> lockRequest(String id);

    Optional<Request> request(String id);

    List<Request> requests(RequestStatus status, String invoiceId);

    void decide(String id, RequestStatus status, String by, String note, Instant at);

    void executed(String id, String paymentId);

    /** Tổng tiền hoàn đang chờ duyệt hoặc đã duyệt mà chưa chi. */
    long openRefunds(String invoiceId);

    boolean hasPending(String invoiceId, RequestKind kind);

    void rejectPending(String invoiceId, String note, Instant at);
}
