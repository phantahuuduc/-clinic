package vn.songtu.clinic.application.booking.out;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import vn.songtu.clinic.application.booking.Appointment;
import vn.songtu.clinic.application.booking.Appointment.CancelBy;
import vn.songtu.clinic.application.booking.in.AppointmentView;
import vn.songtu.clinic.application.shared.Page;
import vn.songtu.clinic.domain.booking.AppointmentStatus;
import vn.songtu.clinic.domain.schedule.Slots.Slot;

public interface AppointmentStore {

    void insert(Appointment a, String createdBy, Instant now);

    Optional<Appointment> find(String id);

    Optional<Appointment> lock(String id);

    Optional<AppointmentView> view(String id);

    List<AppointmentView> ofOwner(String userId, int limit);

    boolean ownedBy(String id, String userId);

    Page<AppointmentView> search(LocalDate from, LocalDate to, AppointmentStatus status, String q, int page, int size);

    List<AppointmentView> activeInShift(String shiftId, Instant from);

    /** Lịch chưa kết thúc và chưa qua giờ của một hồ sơ. */
    List<AppointmentView> upcoming(String patientId, Instant now);

    /** Số lần vắng từ {@code since}. */
    int noShows(String patientId, Instant since);

    Map<String, Integer> loadByDoctor(LocalDate day);

    /** Đổi trạng thái kèm điều kiện trạng thái cũ. False nghĩa là người khác đã đổi trước. */
    boolean transition(String id, AppointmentStatus from, AppointmentStatus to);

    boolean cancel(String id, AppointmentStatus from, CancelBy by, String reason, Instant at);

    void move(String id, String doctorId, String shiftId, Instant start, Instant end, long price, boolean countReschedule, Instant confirmDeadline, Instant placedAt);

    /** Chuyển khách đã tiếp đón sang ca khác: không giữ khung, giữ giá (QT-26). */
    void moveVisit(String id, String doctorId, String shiftId);

    void log(String appointmentId, String action, AppointmentStatus from, AppointmentStatus to, String actorId, String note, Instant at);

    // Khung giờ

    /** Khung đang trống, hoặc đang do chính lịch này giữ, của bác sĩ từ {@code from}, trong các ca đang mở. */
    List<Slot> takeable(String doctorId, Instant from, Instant to, String ownAppointmentId);

    /** Chiếm khung đang trống. Trả về số khung chiếm được. */
    int hold(Collection<String> slotIds, String appointmentId);

    /** Trả khung, trừ các khung trong {@code keep}. Khung của ca đang xử lý hoặc đã qua thì khóa luôn. */
    void release(String appointmentId, Collection<String> keep, Instant now);

    // Tác vụ nền

    List<Appointment> pendingPast(Instant now, int limit);

    /** Lịch đã xác nhận mà ca đã kết thúc trước {@code endedBefore}, có cộng số phút báo trễ. */
    List<Appointment> missed(Instant endedBefore, int limit);

    List<Appointment> toRemind(Instant now, Instant until, int limit);

    // Danh sách cần gọi

    record Call(String id, String appointmentId, String reason, String result, String note, Instant createdAt) { }

    void addCall(String appointmentId, String reason, Instant now);

    List<Call> openCalls(Instant since);

    Optional<Call> call(String id);

    void finishCall(String id, String result, String note, String by, Instant at);
}
