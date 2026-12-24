package vn.songtu.clinic.application.clinical.out;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import vn.songtu.clinic.application.clinical.in.ClinicalViews.*;
import vn.songtu.clinic.domain.clinical.DrugLine;
import vn.songtu.clinic.domain.clinical.OrderStatus;

public interface EncounterStore {

    /** Phần đầu phiếu khám, chưa kèm danh sách con. */
    record Head(String id, String appointmentId, String patientId, String doctorId, EncounterStatus status, int version, Notes notes, Double weightKg,
                String companionName, Instant completedAt) { }

    record StoredFile(String id, String encounterId, String storageKey, String originalName, String mime) { }

    record DueFollowUp(String id, String patientId, String doctorId, String serviceId, LocalDate suggestedDate, String note) { }

    void create(String id, String appointmentId, Double weightKg, String companionName, Instant now);

    Optional<Head> find(String id);

    Optional<Head> lock(String id);

    Optional<String> idByAppointment(String appointmentId);

    /** Lịch hẹn còn Đang khám của bác sĩ này mà ngày khám đã qua, cũ nhất trước. */
    List<String> unfinished(String doctorId, Instant before);

    /** False nếu phiên bản trong CSDL đã khác. */
    boolean saveNotes(String id, int version, Notes notes);

    void saveChildDetails(String id, Double weightKg, String companionName);

    boolean complete(String id, int version, Instant at);

    List<Order> orders(String encounterId);

    void addOrder(String encounterId, Order order, Instant now);

    void setOrderStatus(String orderId, OrderStatus status);

    List<FileInfo> files(String encounterId);

    void addFile(String id, String encounterId, String orderId, String storageKey, String name, String mime, long size, String sha256, Instant now);

    Optional<StoredFile> file(String id);

    List<Prescription> prescriptions(String encounterId);

    Optional<String> encounterOfPrescription(String prescriptionId);

    /** Ghi đơn cùng các dòng thuốc; đơn nháp cũ của phiếu này bị thay. */
    void saveDraft(String encounterId, String prescriptionId, boolean longTerm, String note, List<DrugLine> items);

    void deleteDraft(String encounterId);

    void issue(String prescriptionId, String code, Instant at);

    void markReplaced(String oldId, String newId, String reason);

    List<Addendum> addenda(String encounterId);

    void addAddendum(String encounterId, String content, String reason, String doctorId, Instant at);

    List<HistoryItem> history(String patientId);

    /** Bác sĩ có lịch hẹn với người bệnh này trong ngày, hoặc đã từng khám (SDS mục 5). */
    boolean doctorMaySee(String doctorId, String patientId, Instant dayStart, Instant dayEnd);

    // Mở khẩn cấp

    void grant(String adminId, String patientId, String reason, Instant now, Instant expiresAt);

    boolean granted(String adminId, String patientId, Instant now);

    // Tái khám

    void addFollowUp(String encounterId, String patientId, String doctorId, String serviceId, LocalDate date, String note);

    List<FollowUp> openFollowUps(String ownerUserId);

    List<DueFollowUp> followUpsToRemind(LocalDate from, LocalDate until);

    int expireFollowUps(LocalDate suggestedBefore);
}
