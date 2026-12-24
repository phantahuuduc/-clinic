package vn.songtu.clinic.application.schedule.out;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import vn.songtu.clinic.application.catalog.in.CatalogUseCases.Holiday;
import vn.songtu.clinic.application.schedule.Shift;
import vn.songtu.clinic.application.schedule.in.ScheduleUseCases.ShiftView;
import vn.songtu.clinic.domain.schedule.ShiftStatus;
import vn.songtu.clinic.domain.schedule.Slots.Slot;

public interface ShiftStore {

    /** Khóa dòng bác sĩ rồi dòng phòng, để hai người xếp ca cùng lúc phải lần lượt (SDS 3.3). */
    void lockDoctorAndRoom(String doctorId, String roomId);

    /** Ca đã công bố hoặc đang xử lý, giao với khoảng này, cùng bác sĩ hoặc cùng phòng. */
    List<Shift> overlapping(String doctorId, String roomId, Instant start, Instant end, String exceptShiftId);

    void insert(Shift shift);

    Optional<Shift> find(String id);

    Optional<Shift> lock(String id);

    boolean changeStatus(String id, ShiftStatus from, ShiftStatus to);

    void beginCut(String id, Instant from, String reason);

    void finishTrim(String id, Instant newEnd);

    void delete(String id);

    void setDelay(String id, int minutes);

    void insertSlots(Shift shift, List<Instant> starts);

    void blockOpenSlots(String shiftId, Instant from);

    void deleteSlots(String shiftId, Instant from);

    /** Khung còn trống của những bác sĩ nhận dịch vụ này, trong các ca đã công bố, xếp theo bác sĩ rồi giờ. */
    List<OpenSlot> openSlots(String serviceId, String doctorId, Instant from, Instant to);

    record OpenSlot(String id, String shiftId, String doctorId, Instant startAt, Instant endAt) {
        public Slot toSlot() { return new Slot(id, shiftId, startAt, endAt); }
    }

    List<ShiftView> list(LocalDate from, LocalDate to, String doctorId);

    List<Shift> publishedOn(LocalDate day);

    /** Ca từ {@code from} trở đi, chưa hủy, của bác sĩ này. */
    List<Shift> upcoming(String doctorId, Instant from);

    List<Holiday> holidays(LocalDate from);

    Optional<Holiday> holiday(LocalDate day);

    void saveHoliday(Holiday h);

    boolean deleteHoliday(LocalDate day);
}
