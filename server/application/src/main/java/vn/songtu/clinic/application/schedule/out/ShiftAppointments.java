package vn.songtu.clinic.application.schedule.out;

import java.time.Instant;

/** Điều ca trực cần biết từ bối cảnh lịch hẹn. */
public interface ShiftAppointments {

    /** Số lịch chưa kết thúc trong ca, có phần nằm sau {@code from}. */
    int active(String shiftId, Instant from);
}
