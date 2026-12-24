package vn.songtu.clinic.application.billing.out;

import java.util.List;
import vn.songtu.clinic.application.billing.in.BillingViews.InvoiceSummary;
import vn.songtu.clinic.application.billing.in.BillingViews.Line;
import vn.songtu.clinic.application.billing.in.BillingViews.Payment;
import vn.songtu.clinic.domain.clinic.ClinicSettings;

public interface ReceiptPrinter {

    /** @param copy in lại từ lần thứ hai thì ghi “Bản sao” (TP-03) */
    record Sheet(ClinicSettings.Info clinic, String number, InvoiceSummary invoice, List<Line> lines, List<Payment> payments, boolean copy) { }

    byte[] print(Sheet sheet);
}
