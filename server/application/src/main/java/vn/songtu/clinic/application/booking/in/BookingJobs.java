package vn.songtu.clinic.application.booking.in;

/** Tác vụ nền của lịch hẹn. Trả về số lịch đã xử lý. */
public interface BookingJobs {

    int expireUnconfirmed();

    int markNoShows();

    int remind();

    int forgetOldKeys();
}
