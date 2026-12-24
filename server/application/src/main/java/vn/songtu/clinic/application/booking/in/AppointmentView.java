package vn.songtu.clinic.application.booking.in;

import java.time.Instant;
import java.time.LocalDate;
import vn.songtu.clinic.application.booking.Appointment.CancelBy;
import vn.songtu.clinic.application.booking.Appointment.Source;
import vn.songtu.clinic.domain.booking.AppointmentStatus;

/** Một lịch hẹn kèm tên người bệnh, bác sĩ, dịch vụ, phòng. */
public record AppointmentView(String id, String code, String patientId, String patientCode, String patientName, LocalDate patientDob, String patientPhone,
                              String doctorId, String doctorName, String serviceId, String serviceName, int durationMin, String shiftId, String roomCode,
                              String roomName, Instant startAt, Instant endAt, AppointmentStatus status, Source source, long price, String reason,
                              Instant confirmDeadline, int rescheduleCount, boolean overbook, CancelBy cancelBy, String cancelReason, Instant checkedInAt,
                              int delayMin, String shiftStatus) { }
