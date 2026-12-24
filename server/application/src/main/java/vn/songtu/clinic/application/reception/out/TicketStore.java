package vn.songtu.clinic.application.reception.out;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import vn.songtu.clinic.application.reception.Ticket;
import vn.songtu.clinic.application.reception.in.ReceptionViews.QueueEntry;
import vn.songtu.clinic.application.reception.in.ReceptionViews.ShiftInfo;
import vn.songtu.clinic.domain.reception.PriorityReason;
import vn.songtu.clinic.domain.reception.TicketStatus;

public interface TicketStore {

    /** Số kế tiếp của phòng trong ngày; không dùng lại số. */
    int nextNumber(String roomId, LocalDate day);

    void insert(Ticket t, Instant checkedInAt);

    Optional<Ticket> lock(String id);

    Optional<Ticket> ofAppointment(String appointmentId);

    Optional<QueueEntry> view(String id);

    /** Phiếu trong ngày, kể cả đã xong. */
    List<QueueEntry> ofDay(LocalDate day, String doctorId);

    List<ShiftInfo> shiftsOf(LocalDate day);

    /** Đổi trạng thái có điều kiện: hai màn hình cùng bấm thì chỉ một bên thành công. */
    boolean transition(String id, TicketStatus from, TicketStatus to);

    void called(String id, Instant at);

    void setOrder(String id, Instant orderAt);

    void setPriority(String id, PriorityReason reason);

    void setChildDetails(String id, Double weightKg, String companionName);

    void moveTo(String id, String roomId, int number, Instant orderAt);

    /** Phiếu bị bỏ qua mà ca đã kết thúc trước {@code endedBefore}. */
    List<String> skippedAfterShift(Instant endedBefore);

    /** Phiếu của ngày cũ vẫn còn chờ, đang gọi hoặc bị bỏ qua. */
    List<String> leftFromBefore(LocalDate today);

    /** Lịch để tiếp đón: theo token QR, mã hẹn, hoặc số điện thoại của hồ sơ hay của chủ tài khoản. */
    List<String> findAppointments(String qr, String code, String phone, Instant from, Instant to);

    int overbooked(String shiftId);
}
