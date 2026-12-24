package vn.songtu.clinic.application.billing.in;

import java.time.LocalDate;
import java.util.List;
import vn.songtu.clinic.application.billing.in.BillingViews.*;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Page;
import vn.songtu.clinic.domain.billing.InvoiceStatus;

/** TP-01…05. */
public interface BillingUseCases {

    record PaymentPart(Method method, long amount, String bankRef) { }

    record CloseShift(long countedCash, String diffReason, String handoverNote) { }

    // Ca thu ngân

    CashShift openShift(Actor actor, long openingCash);

    /** Null nếu chưa mở ca. */
    CashShift currentShift(Actor actor);

    CashShift closeShift(Actor actor, CloseShift command);

    List<CashShift> shifts(Actor actor, LocalDate from, LocalDate to);

    // Phiếu thu

    Page<InvoiceSummary> invoices(Actor actor, InvoiceStatus status, LocalDate from, LocalDate to, String q, int page, int size);

    InvoiceDetail invoice(Actor actor, String id);

    InvoiceDetail invoiceOfAppointment(Actor actor, String appointmentId);

    /** Thu một lần, có thể gồm tiền mặt và chuyển khoản. */
    InvoiceDetail pay(Actor actor, String invoiceId, List<PaymentPart> parts, String idempotencyKey);

    byte[] receipt(Actor actor, String invoiceId);

    // Giảm và hoàn

    Request request(Actor actor, String invoiceId, RequestKind kind, long amount, String reason);

    List<Request> requests(Actor actor, RequestStatus status);

    Request decide(Actor actor, String requestId, boolean approve, String note);

    /** Chi tiền hoàn đã duyệt, trong ca thu ngân đang mở (QT-19c). */
    Request executeRefund(Actor actor, String requestId, Method method, String bankRef);
}
