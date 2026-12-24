package vn.songtu.clinic.application.schedule;

import java.time.Instant;
import java.time.LocalDate;
import vn.songtu.clinic.domain.schedule.ShiftStatus;

/** @param cutFrom khi đang xử lý hủy: phần ca từ mốc này trở đi bị bỏ */
public record Shift(String id, String doctorId, String roomId, LocalDate workDate, Instant startAt, Instant endAt, int slotMin, int walkInLimit,
                    ShiftStatus status, String seriesId, int delayMin, Instant cutFrom, String cancelReason) { }
