package vn.songtu.clinic.application.clinical.in;

import java.util.List;
import vn.songtu.clinic.application.booking.in.AppointmentView;
import vn.songtu.clinic.application.clinical.in.ClinicalViews.*;
import vn.songtu.clinic.application.patient.in.PatientUseCases.MedicalNotes;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.domain.clinical.DrugLine;
import vn.songtu.clinic.domain.clinical.OrderStatus;

/** KB-02…07, HS-03. */
public interface ClinicalUseCases {

    record PrescriptionForm(List<DrugLine> items, boolean longTerm, String note, Double weightKg, String companionName) { }

    // Bác sĩ

    Encounter byAppointment(Actor actor, String appointmentId);

    /** Lượt khám từ hôm trước mà bác sĩ này chưa hoàn tất. */
    List<AppointmentView> unfinished(Actor actor);

    Encounter encounter(Actor actor, String encounterId);

    /** @param version phiên bản đang sửa; máy chủ có bản mới hơn thì trả 409 STALE */
    Encounter saveNotes(Actor actor, String encounterId, int version, Notes notes);

    Encounter addOrder(Actor actor, String encounterId, String serviceId);

    Encounter setOrderStatus(Actor actor, String encounterId, String orderId, OrderStatus status);

    /** @param reason bắt buộc khi phiếu đã khóa; tệp được ghi kèm một bổ sung */
    Encounter attach(Actor actor, String encounterId, String orderId, String fileName, byte[] content, String reason);

    Encounter savePrescription(Actor actor, String encounterId, PrescriptionForm form);

    Encounter complete(Actor actor, String encounterId, int version);

    Encounter addAddendum(Actor actor, String encounterId, String content, String reason);

    Encounter replacePrescription(Actor actor, String prescriptionId, PrescriptionForm form, String reason);

    Encounter updateMedical(Actor actor, String encounterId, MedicalNotes notes);

    List<HistoryItem> historyFor(Actor actor, String patientId);

    // Bệnh nhân

    List<HistoryItem> timeline(Actor actor, String patientId);

    Encounter result(Actor actor, String encounterId);

    List<FollowUp> followUps(Actor actor);

    // Chủ phòng khám

    /** Mở bệnh án khẩn cấp trong 30 phút; luôn vào nhật ký. */
    java.time.Instant breakGlass(Actor actor, String patientId, String reason);

    // Dùng chung

    SignedLink fileLink(Actor actor, String fileId);

    /** Đường dẫn đã ký, không cần đăng nhập, sống 5 phút. */
    Download download(String fileId, long expires, String signature);

    /** Bệnh nhân tải đơn của mình, bác sĩ và lễ tân in đơn. */
    byte[] prescriptionPdf(Actor actor, String prescriptionId);

    /** Đơn đang hiệu lực của một lịch hẹn, để lễ tân in; không kèm chẩn đoán. */
    String prescriptionOf(Actor actor, String appointmentId);

    /** Tác vụ nền: nhắc trước 3 ngày, hết hiệu lực sau 14 ngày (QT-20). */
    int sweepFollowUps();
}
