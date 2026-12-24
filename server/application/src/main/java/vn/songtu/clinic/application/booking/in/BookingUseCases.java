package vn.songtu.clinic.application.booking.in;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import vn.songtu.clinic.application.reception.in.ReceptionViews.Position;
import vn.songtu.clinic.application.schedule.in.ScheduleUseCases.Availability;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Page;
import vn.songtu.clinic.domain.booking.AppointmentStatus;

/** LH-01…04, TD-03, TD-05. */
public interface BookingUseCases {

    /** @param doctorId null là “bác sĩ nào cũng được”
     *  @param expectedPrice giá khách đã thấy (QT-27)
     *  @param followUpId đề nghị tái khám dẫn tới lịch này, có thể null */
    record Book(String patientId, String serviceId, String doctorId, Instant startAt, String reason, Long expectedPrice, String followUpId) { }

    record Reschedule(String doctorId, Instant startAt, Long expectedPrice) { }

    /** Dạng bệnh nhân thấy: kèm QR, những việc còn làm được, và vị trí hàng đợi khi đã tiếp đón (LH-07). */
    record Ticket(AppointmentView appointment, String qr, boolean canReschedule, boolean canCancel, Instant changeBefore, int reschedulesLeft,
                  Position queue) { }

    record CallTask(String id, String reason, String result, String note, Instant createdAt, AppointmentView appointment) { }

    enum CallResult { COMING, CANCELLED, NO_ANSWER }

    Ticket book(Actor actor, Book command, String idempotencyKey);

    List<Ticket> mine(Actor actor);

    Ticket ticket(Actor actor, String id);

    Ticket rescheduleMine(Actor actor, String id, Reschedule command);

    Ticket cancelMine(Actor actor, String id, String reason);

    AppointmentView bookByPhone(Actor actor, Book command, String idempotencyKey);

    AppointmentView confirm(Actor actor, String id);

    AppointmentView reject(Actor actor, String id, String reason);

    AppointmentView reschedule(Actor actor, String id, Reschedule command);

    /** Giờ trống để đổi lịch này, kèm đúng số tiền sẽ áp dụng. Bệnh nhân chỉ xem được lịch của mình. */
    List<Availability> openings(Actor actor, String id, LocalDate from, LocalDate to);

    /** @param byPatient khách yêu cầu hủy; ngược lại tính cho phòng khám */
    AppointmentView cancel(Actor actor, String id, String reason, boolean byPatient);

    Page<AppointmentView> search(Actor actor, LocalDate from, LocalDate to, AppointmentStatus status, String q, int page, int size);

    /** Lịch còn phải xử lý của một ca đang hủy (QT-08). */
    List<AppointmentView> affected(Actor actor, String shiftId);

    List<CallTask> calls(Actor actor);

    void finishCall(Actor actor, String callId, CallResult result, String note);
}
