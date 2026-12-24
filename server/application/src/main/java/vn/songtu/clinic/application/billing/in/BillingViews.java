package vn.songtu.clinic.application.billing.in;

import java.time.Instant;
import java.util.List;
import vn.songtu.clinic.domain.billing.InvoiceStatus;

public final class BillingViews {

    private BillingViews() { }

    public enum Method { CASH, TRANSFER }

    public enum PaymentKind { PAY, REFUND }

    public enum RequestKind { DISCOUNT, REFUND }

    public enum RequestStatus { PENDING, APPROVED, REJECTED, EXECUTED }

    public record InvoiceSummary(String id, String code, InvoiceStatus status, String appointmentId, String appointmentCode, String patientId, String patientName,
                                 String patientPhone, String doctorName, String serviceName, long subtotal, long discount, long total, long paid, long refunded,
                                 Instant createdAt, Instant issuedAt) { }

    public record Line(String name, long amount) { }

    public record Payment(String id, PaymentKind kind, Method method, long amount, String bankRef, String reason, Instant at, String cashierName) { }

    public record Request(String id, String invoiceId, String invoiceCode, String patientName, RequestKind kind, long amount, String reason, RequestStatus status,
                          String requestedByName, Instant requestedAt, String decidedByName, Instant decidedAt, String decisionNote) { }

    /** @param vietQr null khi không còn gì để thu
     *  @param otherDebt nợ của các lượt khám khác */
    public record InvoiceDetail(InvoiceSummary invoice, List<Line> lines, List<Payment> payments, List<Request> requests, long remaining, String vietQr,
                                String bankAccount, String bankHolder, long otherDebt) { }

    /** @param expectedCash tiền mặt phải có trong két: đầu ca + thu − hoàn */
    public record CashShift(String id, String cashierName, Instant openedAt, long openingCash, Instant closedAt, long cashIn, long cashOut, long transferIn,
                            long transferOut, long expectedCash, Long countedCash, String diffReason, String handoverNote, int unpaidInvoices) { }
}
