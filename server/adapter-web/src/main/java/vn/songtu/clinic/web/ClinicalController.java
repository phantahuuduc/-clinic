package vn.songtu.clinic.web;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import vn.songtu.clinic.application.booking.in.AppointmentView;
import vn.songtu.clinic.application.clinical.in.ClinicalUseCases;
import vn.songtu.clinic.application.clinical.in.ClinicalUseCases.PrescriptionForm;
import vn.songtu.clinic.application.clinical.in.ClinicalViews.*;
import vn.songtu.clinic.application.patient.in.PatientUseCases.MedicalNotes;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.domain.clinical.OrderStatus;

@RestController
@RequestMapping("/api/v1")
public class ClinicalController {

    record NotesBody(int version, Notes notes) { }
    record OrderBody(String serviceId) { }
    record OrderStatusBody(OrderStatus status) { }
    record CompleteBody(int version) { }
    record AddendumBody(String content, String reason) { }
    record ReplaceBody(PrescriptionForm form, String reason) { }
    record ReasonBody(String reason) { }
    record GrantBody(Instant expiresAt) { }
    record IdBody(String id) { }

    private final ClinicalUseCases clinical;

    public ClinicalController(ClinicalUseCases clinical) { this.clinical = clinical; }

    // Bác sĩ

    @GetMapping("/doctor/appointments/{id}/encounter")
    public Encounter byAppointment(Actor actor, @PathVariable("id") String id) { return clinical.byAppointment(actor, id); }

    @GetMapping("/doctor/unfinished")
    public List<AppointmentView> unfinished(Actor actor) { return clinical.unfinished(actor); }

    @GetMapping("/doctor/encounters/{id}")
    public Encounter encounter(Actor actor, @PathVariable("id") String id) { return clinical.encounter(actor, id); }

    @PutMapping("/doctor/encounters/{id}")
    public Encounter saveNotes(Actor actor, @PathVariable("id") String id, @RequestBody NotesBody body) { return clinical.saveNotes(actor, id, body.version(), body.notes()); }

    @PostMapping("/doctor/encounters/{id}/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public Encounter addOrder(Actor actor, @PathVariable("id") String id, @RequestBody OrderBody body) { return clinical.addOrder(actor, id, body.serviceId()); }

    @PutMapping("/doctor/encounters/{id}/orders/{orderId}")
    public Encounter orderStatus(Actor actor, @PathVariable("id") String id, @PathVariable("orderId") String orderId, @RequestBody OrderStatusBody body) {
        return clinical.setOrderStatus(actor, id, orderId, body.status());
    }

    @PostMapping(value = "/doctor/encounters/{id}/files", consumes = "multipart/form-data")
    @ResponseStatus(HttpStatus.CREATED)
    public Encounter attach(Actor actor, @PathVariable("id") String id, @RequestParam("file") MultipartFile file, @RequestParam(value = "orderId", required = false) String orderId,
                            @RequestParam(value = "reason", required = false) String reason) throws IOException {
        return clinical.attach(actor, id, orderId, file.getOriginalFilename(), file.getBytes(), reason);
    }

    @PutMapping("/doctor/encounters/{id}/prescription")
    public Encounter prescription(Actor actor, @PathVariable("id") String id, @RequestBody PrescriptionForm body) { return clinical.savePrescription(actor, id, body); }

    @PostMapping("/doctor/encounters/{id}/complete")
    public Encounter complete(Actor actor, @PathVariable("id") String id, @RequestBody CompleteBody body) { return clinical.complete(actor, id, body.version()); }

    @PostMapping("/doctor/encounters/{id}/addenda")
    @ResponseStatus(HttpStatus.CREATED)
    public Encounter addendum(Actor actor, @PathVariable("id") String id, @RequestBody AddendumBody body) { return clinical.addAddendum(actor, id, body.content(), body.reason()); }

    @PutMapping("/doctor/encounters/{id}/medical")
    public Encounter medical(Actor actor, @PathVariable("id") String id, @RequestBody MedicalNotes body) { return clinical.updateMedical(actor, id, body); }

    @PostMapping("/doctor/prescriptions/{id}/replace")
    public Encounter replace(Actor actor, @PathVariable("id") String id, @RequestBody ReplaceBody body) { return clinical.replacePrescription(actor, id, body.form(), body.reason()); }

    @GetMapping("/doctor/prescriptions/{id}/pdf")
    public ResponseEntity<byte[]> doctorPdf(Actor actor, @PathVariable("id") String id) { return pdf(clinical.prescriptionPdf(actor, id), "don-thuoc.pdf"); }

    @GetMapping("/doctor/patients/{id}/history")
    public List<HistoryItem> history(Actor actor, @PathVariable("id") String id) { return clinical.historyFor(actor, id); }

    @GetMapping("/doctor/files/{id}/link")
    public SignedLink doctorFile(Actor actor, @PathVariable("id") String id) { return clinical.fileLink(actor, id); }

    // Bệnh nhân

    @GetMapping("/me/patients/{id}/timeline")
    public List<HistoryItem> timeline(Actor actor, @PathVariable("id") String id) { return clinical.timeline(actor, id); }

    @GetMapping("/me/encounters/{id}")
    public Encounter result(Actor actor, @PathVariable("id") String id) { return clinical.result(actor, id); }

    @GetMapping("/me/prescriptions/{id}/pdf")
    public ResponseEntity<byte[]> myPdf(Actor actor, @PathVariable("id") String id) { return pdf(clinical.prescriptionPdf(actor, id), "don-thuoc.pdf"); }

    @GetMapping("/me/files/{id}/link")
    public SignedLink myFile(Actor actor, @PathVariable("id") String id) { return clinical.fileLink(actor, id); }

    @GetMapping("/me/follow-ups")
    public List<FollowUp> followUps(Actor actor) { return clinical.followUps(actor); }

    // Lễ tân in đơn

    @GetMapping("/desk/appointments/{id}/prescription")
    public IdBody deskPrescription(Actor actor, @PathVariable("id") String id) { return new IdBody(clinical.prescriptionOf(actor, id)); }

    @GetMapping("/desk/prescriptions/{id}/pdf")
    public ResponseEntity<byte[]> deskPdf(Actor actor, @PathVariable("id") String id) { return pdf(clinical.prescriptionPdf(actor, id), "don-thuoc.pdf"); }

    // Chủ phòng khám mở khẩn cấp

    @PostMapping("/admin/records/{patientId}/break-glass")
    public GrantBody breakGlass(Actor actor, @PathVariable("patientId") String patientId, @RequestBody ReasonBody body) {
        return new GrantBody(clinical.breakGlass(actor, patientId, body.reason()));
    }

    @GetMapping("/admin/records/{patientId}")
    public List<HistoryItem> record(Actor actor, @PathVariable("patientId") String patientId) { return clinical.historyFor(actor, patientId); }

    @GetMapping("/admin/encounters/{id}")
    public Encounter adminEncounter(Actor actor, @PathVariable("id") String id) { return clinical.encounter(actor, id); }

    // Tệp qua liên kết đã ký

    @GetMapping("/files/{id}")
    public ResponseEntity<byte[]> download(@PathVariable("id") String id, @RequestParam("expires") long expires, @RequestParam("signature") String signature) {
        Download d = clinical.download(id, expires, signature);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(d.mime())).header(HttpHeaders.CACHE_CONTROL, "private, no-store")
            .header("X-Content-Type-Options", "nosniff").header(HttpHeaders.CONTENT_DISPOSITION, disposition(d.name())).body(d.content());
    }

    static ResponseEntity<byte[]> pdf(byte[] content, String name) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).header(HttpHeaders.CACHE_CONTROL, "private, no-store")
            .header(HttpHeaders.CONTENT_DISPOSITION, disposition(name)).body(content);
    }

    private static String disposition(String name) { return "inline; filename*=UTF-8''" + URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20"); }
}
