package vn.songtu.clinic.application.visit;

/** Các mốc của một lượt khám, để phiếu khám và phiếu thu đi cùng hàng đợi. Luôn được gọi trong giao dịch gây ra mốc đó. */
public interface VisitListener {

    /** Đã tiếp đón: tạo phiếu thu nháp (QT-16). */
    default void checkedIn(String appointmentId) { }

    /** Vào phòng khám lần đầu: mở phiếu khám, tạo chỉ định trong gói (QT-16b). */
    default void started(String appointmentId) { }

    /** Bỏ về trước khi khám: hủy phiếu thu nháp. */
    default void abandoned(String appointmentId) { }

    /** Chỉ định phát sinh thay đổi: tính lại phiếu thu nháp. */
    default void ordersChanged(String appointmentId) { }

    /** Bác sĩ hoàn tất: chốt phiếu thu. */
    default void completed(String appointmentId) { }
}
