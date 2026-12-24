package vn.songtu.clinic.application.visit;

/** Các mốc của một lượt khám, để phiếu khám và phiếu thu đi cùng hàng đợi. Luôn được gọi trong giao dịch gây ra mốc đó. */
public interface VisitListener {

    /** Gọi lần lượt theo thứ tự: phiếu khám phải có chỉ định trước rồi phiếu thu mới tính tiền. */
    static VisitListener all(VisitListener... each) {
        return new VisitListener() {
            @Override public void checkedIn(String id) { for (VisitListener v : each) v.checkedIn(id); }
            @Override public void started(String id) { for (VisitListener v : each) v.started(id); }
            @Override public void abandoned(String id) { for (VisitListener v : each) v.abandoned(id); }
            @Override public void ordersChanged(String id) { for (VisitListener v : each) v.ordersChanged(id); }
            @Override public void completed(String id) { for (VisitListener v : each) v.completed(id); }
        };
    }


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
