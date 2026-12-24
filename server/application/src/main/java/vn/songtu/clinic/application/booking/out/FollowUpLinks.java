package vn.songtu.clinic.application.booking.out;

/** Nối lịch hẹn với đề nghị tái khám (QT-20). */
public interface FollowUpLinks {

    /** False nếu đề nghị không thuộc người bệnh này, đã đặt hoặc đã hết hạn. */
    boolean use(String followUpId, String patientId, String appointmentId);

    /** Lịch bị hủy thì đề nghị quay về chưa đặt. */
    void release(String appointmentId);
}
