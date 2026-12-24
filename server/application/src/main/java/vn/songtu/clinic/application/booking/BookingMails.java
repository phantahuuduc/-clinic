package vn.songtu.clinic.application.booking;

import java.time.Clock;
import vn.songtu.clinic.application.booking.in.AppointmentView;
import vn.songtu.clinic.application.booking.out.AppointmentStore;
import vn.songtu.clinic.application.clinic.out.SettingsStore;
import vn.songtu.clinic.application.identity.out.UserStore;
import vn.songtu.clinic.application.notification.Mail;
import vn.songtu.clinic.application.notification.out.Outbox;
import vn.songtu.clinic.application.patient.out.PatientStore;
import vn.songtu.clinic.domain.shared.Ids;
import vn.songtu.clinic.domain.shared.VnTime;

/** Thư về lịch hẹn. QT-23: không nhắc tới triệu chứng, chẩn đoán hay tên dịch vụ. Khách không có email thì vào danh sách cần gọi. */
public final class BookingMails {

    public static final String REMINDER = "REMINDER";

    private final Outbox outbox;
    private final AppointmentStore appointments;
    private final PatientStore patients;
    private final UserStore users;
    private final SettingsStore settings;
    private final Clock clock;

    public BookingMails(Outbox outbox, AppointmentStore appointments, PatientStore patients, UserStore users, SettingsStore settings, Clock clock) {
        this.outbox = outbox;
        this.appointments = appointments;
        this.patients = patients;
        this.users = users;
        this.settings = settings;
        this.clock = clock;
    }

    void placed(AppointmentView a) {
        if (a.confirmDeadline() != null) {
            send(a, "BOOKED", "Phòng khám đã nhận yêu cầu " + a.code(), "Yêu cầu đặt lịch của bạn đang chờ phòng khám xác nhận, chậm nhất lúc "
                + VnTime.full(a.confirmDeadline()) + ".", false);
        } else {
            send(a, "BOOKED", "Lịch hẹn " + a.code() + " đã được xác nhận", "Lịch hẹn của bạn đã được xác nhận. Hãy đến trước giờ hẹn 10 đến 15 phút và đưa mã QR tại quầy.", false);
        }
    }

    void confirmed(AppointmentView a) {
        send(a, "CONFIRMED", "Lịch hẹn " + a.code() + " đã được xác nhận", "Phòng khám đã xác nhận lịch hẹn của bạn. Hãy đến trước giờ hẹn 10 đến 15 phút.", true);
    }

    void moved(AppointmentView a, boolean byClinic) {
        outbox.cancelPending(a.id(), REMINDER);
        send(a, "MOVED", "Lịch hẹn " + a.code() + " đã đổi giờ", byClinic ? "Phòng khám đã chuyển lịch hẹn của bạn sang giờ mới dưới đây." : "Lịch hẹn của bạn đã được đổi.", byClinic);
    }

    void cancelled(AppointmentView a, String why, boolean mustReach) {
        outbox.cancelPending(a.id(), REMINDER);
        send(a, "CANCELLED", "Lịch hẹn " + a.code() + " đã hủy", why, mustReach);
    }

    /** Khóa chống trùng gồm cả giờ hẹn: đổi giờ thì được nhắc lại theo giờ mới, còn cùng một giờ chỉ nhắc một lần. */
    void remind(AppointmentView a) {
        String to = email(a.patientId());
        if (to == null) appointments.addCall(a.id(), REMINDER, clock.instant());
        else outbox.add(new Mail(REMINDER + ":" + a.id() + ":" + a.startAt().getEpochSecond(), REMINDER, to, "Nhắc lịch khám " + VnTime.full(a.startAt()),
            body(a, "Bạn có lịch khám trong 24 giờ tới."), a.id(), clock.instant()));
    }

    /** @param mustReach thay đổi do phòng khám: không có email thì lễ tân phải gọi báo */
    private void send(AppointmentView a, String type, String subject, String lead, boolean mustReach) {
        String to = email(a.patientId());
        if (to != null) outbox.add(new Mail(type + ":" + Ids.next(), type, to, subject, body(a, lead), a.id(), clock.instant()));
        else if (mustReach) appointments.addCall(a.id(), type, clock.instant());
    }

    private String body(AppointmentView a, String lead) {
        var info = settings.load().info();
        return "Chào " + a.patientName() + ",\n\n" + lead + "\n\nMã hẹn: " + a.code() + "\nGiờ khám: " + VnTime.full(a.startAt()) + "\nBác sĩ: " + a.doctorName()
            + "\nPhòng: " + a.roomName() + "\nĐịa chỉ: " + info.address() + "\n\nCần đổi hoặc hủy, gọi " + info.hotline() + ".\n" + info.name();
    }

    private String email(String patientId) {
        return patients.find(patientId).filter(p -> p.ownerUserId() != null).flatMap(p -> users.find(p.ownerUserId())).map(u -> u.email()).orElse(null);
    }
}
