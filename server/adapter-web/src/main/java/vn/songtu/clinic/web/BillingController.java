package vn.songtu.clinic.web;

import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.songtu.clinic.application.billing.in.BillingUseCases;
import vn.songtu.clinic.application.billing.in.BillingUseCases.CloseShift;
import vn.songtu.clinic.application.billing.in.BillingUseCases.PaymentPart;
import vn.songtu.clinic.application.billing.in.BillingViews.*;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Page;
import vn.songtu.clinic.domain.billing.InvoiceStatus;

@RestController
@RequestMapping("/api/v1")
public class BillingController {

    record OpenBody(long openingCash) { }
    record PayBody(List<PaymentPart> parts) { }
    record RequestBodyDto(RequestKind kind, long amount, String reason) { }
    record DecideBody(boolean approve, String note) { }
    record RefundBody(Method method, String bankRef) { }
    /** {@code shift} null khi chưa mở ca. */
    record CurrentShift(CashShift shift) { }

    private final BillingUseCases billing;

    public BillingController(BillingUseCases billing) { this.billing = billing; }

    @PostMapping("/desk/cash-shifts")
    @ResponseStatus(HttpStatus.CREATED)
    public CashShift open(Actor actor, @RequestBody OpenBody body) { return billing.openShift(actor, body.openingCash()); }

    @GetMapping("/desk/cash-shifts/current")
    public CurrentShift current(Actor actor) { return new CurrentShift(billing.currentShift(actor)); }

    @PostMapping("/desk/cash-shifts/current/close")
    public CashShift close(Actor actor, @RequestBody CloseShift body) { return billing.closeShift(actor, body); }

    @GetMapping("/desk/cash-shifts")
    public List<CashShift> shifts(Actor actor, @RequestParam("from") LocalDate from, @RequestParam("to") LocalDate to) { return billing.shifts(actor, from, to); }

    @GetMapping("/desk/invoices")
    public Page<InvoiceSummary> invoices(Actor actor, @RequestParam(value = "status", required = false) InvoiceStatus status, @RequestParam(value = "from", required = false) LocalDate from,
                                         @RequestParam(value = "to", required = false) LocalDate to, @RequestParam(value = "q", required = false) String q,
                                         @RequestParam(value = "page", defaultValue = "0") int page, @RequestParam(value = "size", defaultValue = "50") int size) {
        return billing.invoices(actor, status, from, to, q, page, size);
    }

    @GetMapping("/desk/invoices/{id}")
    public InvoiceDetail invoice(Actor actor, @PathVariable("id") String id) { return billing.invoice(actor, id); }

    @PostMapping("/desk/invoices/{id}/payments")
    public InvoiceDetail pay(Actor actor, @PathVariable("id") String id, @RequestHeader(value = BookingController.KEY, required = false) String key, @RequestBody PayBody body) {
        return billing.pay(actor, id, body.parts(), key);
    }

    @PostMapping("/desk/invoices/{id}/receipt")
    public ResponseEntity<byte[]> receipt(Actor actor, @PathVariable("id") String id) { return ClinicalController.pdf(billing.receipt(actor, id), "bien-lai.pdf"); }

    @PostMapping("/desk/invoices/{id}/requests")
    @ResponseStatus(HttpStatus.CREATED)
    public Request request(Actor actor, @PathVariable("id") String id, @RequestBody RequestBodyDto body) { return billing.request(actor, id, body.kind(), body.amount(), body.reason()); }

    @GetMapping("/desk/requests")
    public List<Request> requests(Actor actor, @RequestParam(value = "status", required = false) RequestStatus status) { return billing.requests(actor, status); }

    @PostMapping("/desk/requests/{id}/execute")
    public Request execute(Actor actor, @PathVariable("id") String id, @RequestBody RefundBody body) { return billing.executeRefund(actor, id, body.method(), body.bankRef()); }

    @PostMapping("/admin/requests/{id}/decide")
    public Request decide(Actor actor, @PathVariable("id") String id, @RequestBody DecideBody body) { return billing.decide(actor, id, body.approve(), body.note()); }

    @GetMapping("/me/appointments/{id}/invoice")
    public InvoiceDetail mine(Actor actor, @PathVariable("id") String id) { return billing.invoiceOfAppointment(actor, id); }

    @GetMapping("/desk/appointments/{id}/invoice")
    public InvoiceDetail ofAppointment(Actor actor, @PathVariable("id") String id) { return billing.invoiceOfAppointment(actor, id); }
}
