package vn.songtu.clinic.application.clinical.in;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import vn.songtu.clinic.application.booking.in.AppointmentView;
import vn.songtu.clinic.application.patient.in.PatientViews.Allergy;
import vn.songtu.clinic.domain.clinical.DrugLine;
import vn.songtu.clinic.domain.clinical.OrderStatus;
import vn.songtu.clinic.domain.clinical.Vitals;
import vn.songtu.clinic.domain.patient.AllergyStatus;
import vn.songtu.clinic.domain.patient.Gender;

public final class ClinicalViews {

    private ClinicalViews() { }

    public enum EncounterStatus { DRAFT, COMPLETED }

    public enum PrescriptionStatus { DRAFT, ISSUED, REPLACED }

    public record Notes(Vitals vitals, String symptoms, String examination, String diagnosis, String icd10, String advice, LocalDate followUpDate, String followUpNote) { }

    public record Order(String id, String serviceId, String name, long price, boolean inPackage, OrderStatus status) { }

    public record FileInfo(String id, String orderId, String name, String mime, long size, Instant createdAt) { }

    public record Prescription(String id, String code, PrescriptionStatus status, String replacesId, String replaceReason, boolean longTerm, String note,
                               Instant issuedAt, List<DrugLine> items) { }

    public record Addendum(String content, String reason, String doctorName, Instant at) { }

    public record PatientMedical(String id, String code, String fullName, LocalDate dob, String age, Gender gender, AllergyStatus allergyStatus,
                                 List<Allergy> allergies, String chronicNotes, boolean needsWeight) { }

    /** Toàn bộ một lượt khám. {@code editable} là bác sĩ đang xem có sửa được không. */
    public record Encounter(String id, EncounterStatus status, int version, AppointmentView appointment, PatientMedical patient, Notes notes, Double weightKg,
                            String companionName, List<Order> orders, List<FileInfo> files, List<Prescription> prescriptions, List<Addendum> addenda,
                            Instant completedAt, boolean editable) { }

    /** Một dòng trong dòng thời gian khám (HS-03). */
    public record HistoryItem(String encounterId, String appointmentId, Instant at, String doctorName, String serviceName, String diagnosis,
                              String prescriptionId, int fileCount) { }

    public record FollowUp(String id, String patientId, String patientName, String doctorId, String doctorName, String serviceId, String serviceName,
                           LocalDate suggestedDate, String note) { }

    public record SignedLink(String url, Instant expiresAt) { }

    public record Download(String name, String mime, byte[] content) { }
}
