package vn.songtu.clinic.domain.billing;

/** DRAFT: đang khám. ISSUED: chờ thu. PARTIAL: còn nợ. */
public enum InvoiceStatus {

    DRAFT, ISSUED, PARTIAL, PAID, VOID;

    public boolean isPayable() { return this == ISSUED || this == PARTIAL; }

    /** Trạng thái của phiếu đã chốt. QT-17b: tổng bằng 0 là đã thu. */
    public static InvoiceStatus of(long total, long paid) { return paid >= total ? PAID : paid > 0 ? PARTIAL : ISSUED; }
}
