package vn.songtu.clinic.application.reception.out;

public interface Debts {

    /** Tiền còn nợ của người bệnh từ các lượt khám trước {@code exceptAppointmentId}. */
    long owedBy(String patientId, String exceptAppointmentId);
}
