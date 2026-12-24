package vn.songtu.clinic.application.booking;

import java.time.Instant;
import vn.songtu.clinic.domain.booking.AppointmentStatus;

/** @param placedAt lần cuối chọn giờ, dùng để biết có cần nhắc 24 giờ hay không
 *  @param overbook khách chèn thêm, không giữ khung nào */
public record Appointment(String id, String code, String qrToken, String patientId, String doctorId, String serviceId, String shiftId,
                          Instant startAt, Instant endAt, AppointmentStatus status, Source source, long price, String reason, Instant confirmDeadline,
                          int rescheduleCount, boolean overbook, CancelBy cancelBy, String cancelReason, Instant checkedInAt, Instant placedAt) {

    public enum Source { ONLINE, HOTLINE, WALK_IN }

    /** Tách để báo cáo tỷ lệ hủy do khách và do phòng khám. */
    public enum CancelBy { PATIENT, CLINIC, SYSTEM }
}
