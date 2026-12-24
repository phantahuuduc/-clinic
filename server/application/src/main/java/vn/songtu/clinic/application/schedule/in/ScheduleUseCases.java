package vn.songtu.clinic.application.schedule.in;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import vn.songtu.clinic.application.catalog.in.CatalogUseCases.Holiday;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.domain.schedule.ShiftPlan;
import vn.songtu.clinic.domain.schedule.ShiftStatus;

/** CT-01…04, TD-06. */
public interface ScheduleUseCases {

    /** @param problem null nếu xếp được */
    record PlannedDay(LocalDate date, int slots, String problem) { }

    /** @param acceptSkipped người dùng đã xem các ngày không xếp được và đồng ý bỏ chúng */
    record CreateShifts(ShiftPlan plan, boolean publish, boolean acceptSkipped) { }

    record ShiftView(String id, String doctorId, String doctorName, String roomId, String roomCode, LocalDate workDate, Instant startAt, Instant endAt,
                     int slotMin, int walkInLimit, ShiftStatus status, int delayMin, Instant cutFrom, String cancelReason, int openSlots, int heldSlots) { }

    /** @param pending số lịch còn phải chuyển hoặc hủy trước khi đóng ca */
    record CancelResult(String shiftId, ShiftStatus status, int pending) { }

    /** Các giờ bắt đầu còn đủ khung của một bác sĩ trong một ngày. Không cho biết ai đã đặt. */
    record Availability(String doctorId, String doctorName, LocalDate date, long price, List<Instant> starts) { }

    List<PlannedDay> preview(Actor actor, ShiftPlan plan);

    List<String> create(Actor actor, CreateShifts command);

    void publish(Actor actor, String shiftId);

    void discard(Actor actor, String shiftId);

    /** @param from null là hủy cả ca; có giá trị là rút ngắn, bỏ phần từ mốc đó */
    CancelResult cancel(Actor actor, String shiftId, Instant from, String reason);

    void close(Actor actor, String shiftId);

    void delay(Actor actor, String shiftId, int minutes);

    List<ShiftView> list(Actor actor, LocalDate from, LocalDate to, String doctorId);

    /** @return các ca chuyển sang Đang xử lý vì ngày nghỉ mới */
    List<CancelResult> addHoliday(Actor actor, Holiday holiday);

    void removeHoliday(Actor actor, LocalDate day);

    /** @param desk lễ tân đặt hộ: không áp dụng hạn đặt trước (QT-10) */
    List<Availability> availability(String serviceId, String doctorId, LocalDate from, LocalDate to, boolean desk);
}
