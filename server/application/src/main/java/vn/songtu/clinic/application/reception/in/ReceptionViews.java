package vn.songtu.clinic.application.reception.in;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import vn.songtu.clinic.application.booking.Appointment.Source;
import vn.songtu.clinic.application.booking.in.AppointmentView;
import vn.songtu.clinic.domain.booking.AppointmentStatus;
import vn.songtu.clinic.domain.patient.AllergyStatus;
import vn.songtu.clinic.domain.reception.PriorityReason;
import vn.songtu.clinic.domain.reception.TicketStatus;

public final class ReceptionViews {

    private ReceptionViews() { }

    /** Một dòng trong hàng đợi. Lễ tân chỉ thấy cờ dị ứng, không thấy tên chất. */
    public record QueueEntry(String id, String appointmentId, String label, int number, TicketStatus status, PriorityReason priorityReason, Instant orderAt,
                             int callCount, Instant calledAt, Double weightKg, String companionName, String patientId, String patientName, LocalDate patientDob,
                             AllergyStatus allergyStatus, String doctorId, String doctorName, String serviceName, Instant startAt, Instant checkedInAt,
                             AppointmentStatus appointmentStatus, Source source, boolean overbook, String shiftId) { }

    /** Hàng đợi một phòng hôm nay, đã xếp theo thứ tự gọi. */
    public record RoomQueue(String roomId, String roomCode, String roomName, List<ShiftInfo> shifts, List<QueueEntry> entries) { }

    public record ShiftInfo(String shiftId, String roomId, String doctorId, String doctorName, Instant startAt, Instant endAt, int delayMin, int overbooked, int walkInLimit) { }

    /** Màn hình khu chờ: chỉ có số (TD-08). */
    public record BoardRoom(String roomCode, String roomName, String current, List<String> next) { }

    /** @param ahead số người sẽ được gọi trước */
    public record Position(String label, TicketStatus status, int ahead, int delayMin) { }

    /** @param problem null nếu tiếp đón được ngay; nếu không là lý do kèm mã
     *  @param missing thông tin nên bổ sung tại quầy
     *  @param debt tiền còn nợ từ các lượt trước */
    public record DeskLookup(AppointmentView appointment, String problemCode, String problem, List<String> missing, long debt, Position position) { }
}
