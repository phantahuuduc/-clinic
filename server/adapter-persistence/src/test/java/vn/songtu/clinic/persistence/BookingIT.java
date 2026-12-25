package vn.songtu.clinic.persistence;

import static org.junit.jupiter.api.Assertions.*;
import static vn.songtu.clinic.domain.booking.AppointmentStatus.*;
import static vn.songtu.clinic.persistence.World.MONDAY;
import static vn.songtu.clinic.persistence.World.at;
import static vn.songtu.clinic.persistence.World.refusal;
import static vn.songtu.clinic.persistence.World.refused;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.songtu.clinic.application.booking.Appointment.CancelBy;
import vn.songtu.clinic.application.booking.in.BookingUseCases.Book;
import vn.songtu.clinic.application.booking.in.BookingUseCases.CallResult;
import vn.songtu.clinic.application.booking.in.BookingUseCases.Reschedule;
import vn.songtu.clinic.application.catalog.in.CatalogViews.Service;
import vn.songtu.clinic.application.catalog.in.CatalogViews.ServicePrice;
import vn.songtu.clinic.application.patient.in.PatientUseCases.DeskPatient;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.domain.patient.Gender;
import vn.songtu.clinic.domain.patient.PatientForm;
import vn.songtu.clinic.domain.shared.BusinessException;
import vn.songtu.clinic.domain.shared.Ids;

class BookingIT {

    private static final LocalDate WED = MONDAY.plusDays(2);
    private World w;
    private World.Doctor an;
    private World.Doctor binh;
    private Actor ha;
    private String shift;

    @BeforeEach
    void start() {
        w = new World();
        an = w.doctor("Đỗ Văn An");
        binh = w.doctor("Lê Thị Bình", new ServicePrice(w.khamNoi, 250_000L));
        ha = w.patient("Nguyễn Thu Hà", "0905550118");
        shift = w.shift(an, w.p1, WED, "08:00", "11:00");
    }

    private long held() { return w.count("SELECT COUNT(*) FROM time_slots WHERE status = 'HELD'"); }

    private static Reschedule to(World.Doctor d, LocalDate day, String time, long price) { return new Reschedule(d == null ? null : d.id(), at(day, time), price); }

    @Test
    @DisplayName("LH-01, LH-05: đặt lịch được xác nhận ngay, giữ khung, gửi thư không có thông tin bệnh")
    void book() {
        var t = w.book(ha, an, WED, "09:00");
        assertEquals(CONFIRMED, t.appointment().status());
        assertTrue(t.appointment().code().matches("PK-[A-Z2-9]{6}"));
        assertNotNull(t.qr());
        assertEquals(1, held());
        w.mails.dispatch();
        String mail = w.mailbox.lastTo("0905550118@khach.test");
        assertTrue(mail.contains(t.appointment().code()) && mail.contains("09:00 ngày 06/01/2027"));
        assertFalse(mail.contains("Khám nội"));
    }

    @Test
    @DisplayName("LH-02: 100 yêu cầu cùng một khung, đúng 1 thành công, 99 nhận SLOT_TAKEN")
    void hundredForOneSlot() throws Exception {
        List<String> profiles = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            profiles.add(w.patients.register(w.desk, new DeskPatient(new PatientForm("Khách " + (char) ('A' + i % 26), MONDAY.minusYears(20 + i % 50).minusDays(i), Gender.OTHER,
                String.format("09%08d", i), null, null, null), true, false, true)).id());
        }
        Map<String, Integer> outcomes = new ConcurrentHashMap<>();
        try (var pool = Executors.newFixedThreadPool(100)) {
            List<Callable<Void>> jobs = profiles.stream().<Callable<Void>>map(p -> () -> {
                String result = "OK";
                try {
                    w.booking.bookByPhone(w.desk, new Book(p, w.khamNoi, an.id(), at(WED, "09:00"), null, 200_000L, null), Ids.next());
                } catch (BusinessException e) {
                    result = e.code();
                }
                outcomes.merge(result, 1, Integer::sum);
                return null;
            }).toList();
            for (var f : pool.invokeAll(jobs)) f.get();
        }
        assertEquals(Map.of("OK", 1, "SLOT_TAKEN", 99), outcomes);
        assertEquals(1, held());
        assertEquals(1, w.count("SELECT COUNT(*) FROM appointments"));
    }

    @Test
    @DisplayName("UC-01, LH-01: khung bị lấy thì gợi ý giờ gần nhất")
    void suggestsNearest() {
        w.book(ha, an, WED, "09:00");
        Actor minh = w.patient("Lê Minh", "0905550119");
        var e = refusal(() -> w.book(minh, an, WED, "09:00"));
        assertEquals("SLOT_TAKEN", e.code());
        assertEquals(List.of(at(WED, "08:00").toString(), at(WED, "08:30").toString(), at(WED, "09:30").toString()), e.data().get("nearest"));
    }

    @Test
    @DisplayName("LH-01: bấm hai lần hoặc mạng gửi lại thì chỉ có một lịch, kể cả khi hai lượt chạy song song")
    void idempotent() throws Exception {
        Book request = w.request(ha, an, WED, "09:00");
        try (var pool = Executors.newFixedThreadPool(6)) {
            List<Callable<String>> same = java.util.Collections.nCopies(6, () -> w.booking.book(ha, request, "khoa-1").appointment().id());
            var ids = new java.util.HashSet<String>();
            for (var f : pool.invokeAll(same)) ids.add(f.get());
            assertEquals(1, ids.size());
        }
        refused("IDEMPOTENCY_KEY", () -> w.booking.book(ha, w.request(ha, an, WED, "10:00"), "khoa-1"));
        refused("IDEMPOTENCY_KEY", () -> w.booking.book(ha, request, null));
        w.clock.plus(Duration.ofHours(25));
        assertEquals(1, w.booking.forgetOldKeys());
    }

    @Test
    @DisplayName("QT-03: gói 60 phút giữ 2 khung liền nhau; chỉ còn một khung thì không đặt được")
    void longService() {
        String me = w.selfProfile(ha);
        w.booking.book(ha, new Book(me, w.goi, an.id(), at(WED, "08:00"), null, 900_000L, null), Ids.next());
        assertEquals(2, held());
        Actor minh = w.patient("Lê Minh", "0905550119");
        refused("SLOT_TAKEN", () -> w.booking.book(minh, new Book(w.selfProfile(minh), w.goi, an.id(), at(WED, "10:30"), null, 900_000L, null), Ids.next()));
        assertEquals(2, held(), "đặt hỏng không để lại khung bị giữ");
    }

    @Test
    @DisplayName("QT-04: trước 2 giờ, trong 30 ngày, tối đa 3 lịch, không chồng giờ")
    void bookingLimits() {
        w.shift(an, w.p1, MONDAY, "09:00", "11:00");
        refused("TOO_LATE", () -> w.book(ha, an, MONDAY, "09:30"));
        assertNotNull(w.book(ha, an, MONDAY, "10:00"), "đúng 2 giờ trước thì được");
        w.shift(binh, w.p2, WED, "08:00", "11:00");
        w.book(ha, an, WED, "08:00");
        var clash = refusal(() -> w.booking.book(ha, new Book(w.selfProfile(ha), w.khamNoi, binh.id(), at(WED, "08:00"), null, 250_000L, null), Ids.next()));
        assertEquals("OVERLAP", clash.code());
        w.book(ha, an, WED, "09:00");
        refused("LIMIT", () -> w.book(ha, an, WED, "10:00"));
        w.shift(an, w.p1, MONDAY.plusDays(31), "08:00", "09:00");
        refused("TOO_FAR", () -> w.book(ha, an, MONDAY.plusDays(31), "08:00"));
    }

    @Test
    @DisplayName("QT-04, QT-27: giá chốt lúc đặt; giá đổi giữa chừng thì hỏi lại")
    void priceSnapshot() {
        var t = w.book(ha, an, WED, "09:00");
        w.db.sql("UPDATE services SET price = 300000 WHERE id = :id").p("id", w.khamNoi).update();
        assertEquals(200_000, w.booking.ticket(ha, t.appointment().id()).appointment().price());
        Actor minh = w.patient("Lê Minh", "0905550119");
        var e = refusal(() -> w.book(minh, an, WED, "10:00"));
        assertEquals("PRICE_CHANGED", e.code());
        assertEquals(300_000L, e.data().get("price"));
        assertEquals(1, held());
    }

    @Test
    @DisplayName("LH-01: bác sĩ nào cũng được thì chọn người ít lịch nhất")
    void anyDoctor() {
        w.shift(binh, w.p2, WED, "08:00", "11:00");
        w.book(ha, an, WED, "08:00");
        Actor minh = w.patient("Lê Minh", "0905550119");
        var t = w.booking.book(minh, new Book(w.selfProfile(minh), w.khamNoi, null, at(WED, "09:00"), null, 250_000L, null), Ids.next());
        assertEquals("Lê Thị Bình", t.appointment().doctorName());
    }

    @Test
    @DisplayName("QT-05, LH-03: tắt tự xác nhận thì chờ duyệt; duyệt, từ chối, quá hạn tự hủy và mở khung")
    void manualConfirmation() {
        w.rules(World::manualConfirm);
        String a = w.book(ha, an, WED, "08:00").appointment().id();
        String b = w.book(ha, an, WED, "09:00").appointment().id();
        String c = w.book(ha, an, WED, "10:00").appointment().id();
        assertEquals(at(MONDAY, "10:00"), w.booking.ticket(ha, a).appointment().confirmDeadline());
        assertEquals(CONFIRMED, w.booking.confirm(w.desk, a).status());
        refused("WRONG_STATUS", () -> w.booking.confirm(w.desk, a));
        assertEquals(CancelBy.CLINIC, w.booking.reject(w.desk, b, "Bác sĩ bận").cancelBy());
        assertEquals(2, held());
        w.clock.at(MONDAY, "10:00");
        assertEquals(0, w.booking.expireUnconfirmed(), "đúng hạn vẫn còn duyệt được");
        w.clock.plus(Duration.ofMillis(1));
        refused("CONFIRM_EXPIRED", () -> w.booking.confirm(w.desk, c));
        assertEquals(1, w.booking.expireUnconfirmed());
        assertEquals(CancelBy.SYSTEM, w.booking.ticket(ha, c).appointment().cancelBy());
        assertEquals(1, held());
    }

    @Test
    @DisplayName("QT-05, LH-06: vắng 2 lần trong 90 ngày thì lần sau phải chờ duyệt")
    void noShowsNeedApproval() {
        w.book(ha, an, WED, "08:00");
        w.book(ha, an, WED, "09:00");
        w.clock.at(WED, "11:29");
        assertEquals(0, w.booking.markNoShows());
        w.clock.at(WED, "11:30");
        assertEquals(2, w.booking.markNoShows());
        w.shift(an, w.p1, WED.plusDays(1), "14:00", "16:00");
        assertEquals(PENDING, w.book(ha, an, WED.plusDays(1), "14:00").appointment().status());
        w.shift(an, w.p1, WED.plusDays(100), "08:00", "10:00");
        w.clock.at(WED.plusDays(95), "08:00");
        assertEquals(CONFIRMED, w.book(ha, an, WED.plusDays(100), "08:00").appointment().status());
    }

    @Test
    @DisplayName("QT-06, LH-04: khách hủy đúng 120 phút trước thì được, 119 phút thì không; khung mở lại ngay")
    void cancelInTime() {
        String a = w.book(ha, an, WED, "10:00").appointment().id();
        w.clock.at(WED, "08:01");
        refused("TOO_LATE", () -> w.booking.cancelMine(ha, a, "Bận"));
        w.clock.at(WED, "08:00");
        assertEquals(CANCELLED, w.booking.cancelMine(ha, a, "Bận").appointment().status());
        assertEquals(0, held());
        assertNull(w.booking.ticket(ha, a).qr());
        refused("WRONG_STATUS", () -> w.booking.cancelMine(ha, a, "Bận"));
    }

    @Test
    @DisplayName("QT-07: đổi tối đa 2 lần, giữ mã hẹn, khung cũ mở lại")
    void rescheduleLimit() {
        var t = w.book(ha, an, WED, "08:00");
        String id = t.appointment().id();
        refused("INVALID", () -> w.booking.rescheduleMine(ha, id, new Reschedule(null, null, 200_000L)));
        assertEquals(1, w.booking.rescheduleMine(ha, id, to(null, WED, "09:00", 200_000)).reschedulesLeft());
        var second = w.booking.rescheduleMine(ha, id, to(null, WED, "10:00", 200_000));
        assertEquals(t.appointment().code(), second.appointment().code());
        assertFalse(second.canReschedule());
        assertEquals(1, held());
        refused("RESCHEDULE_LIMIT", () -> w.booking.rescheduleMine(ha, id, to(null, WED, "08:00", 200_000)));
        assertEquals(2, w.booking.reschedule(w.desk, id, to(null, WED, "08:00", 200_000)).rescheduleCount(), "lễ tân đổi không tính vào lượt của khách");
    }

    @Test
    @DisplayName("QT-07: khung mới bị lấy thì lịch cũ còn nguyên")
    void failedRescheduleKeepsOld() {
        String id = w.book(ha, an, WED, "08:00").appointment().id();
        w.book(w.patient("Lê Minh", "0905550119"), an, WED, "09:00");
        refused("SLOT_TAKEN", () -> w.booking.rescheduleMine(ha, id, to(null, WED, "09:00", 200_000)));
        assertEquals(at(WED, "08:00"), w.booking.ticket(ha, id).appointment().startAt());
        assertEquals(2, held());
    }

    @Test
    @DisplayName("QT-07: dời một khung khi dịch vụ chiếm hai khung thì dùng lại khung chung")
    void overlappingReschedule() {
        String id = w.booking.book(ha, new Book(w.selfProfile(ha), w.goi, an.id(), at(WED, "08:00"), null, 900_000L, null), Ids.next()).appointment().id();
        var t = w.booking.rescheduleMine(ha, id, to(null, WED, "08:30", 900_000));
        assertEquals(at(WED, "09:30"), t.appointment().endAt());
        assertEquals(2, held());
        assertEquals(1, w.count("SELECT COUNT(*) FROM time_slots WHERE status = 'OPEN' AND start_at = '2027-01-06 01:00:00'"));
    }

    @Test
    @DisplayName("QT-07: đổi bác sĩ thì tính giá mới và khách phải xác nhận")
    void rescheduleToOtherDoctor() {
        w.shift(binh, w.p2, WED, "08:00", "11:00");
        String id = w.book(ha, an, WED, "08:00").appointment().id();
        refused("PRICE_CHANGED", () -> w.booking.rescheduleMine(ha, id, to(binh, WED, "08:00", 200_000)));
        assertEquals(250_000, w.booking.rescheduleMine(ha, id, to(binh, WED, "08:00", 250_000)).appointment().price());
    }

    @Test
    @DisplayName("QT-08, CT-04: ca bị hủy, chuyển hoặc hủy hết lịch mới đóng được; giá giữ nguyên, khách không mất lượt đổi")
    void clinicCancelsShift() {
        w.shift(binh, w.p2, WED, "08:00", "11:00");
        String a = w.book(ha, an, WED, "08:00").appointment().id();
        String b = w.book(w.patient("Lê Minh", "0905550119"), an, WED, "09:00").appointment().id();
        assertEquals(2, w.schedule.cancel(w.admin, shift, null, "Bác sĩ ốm").pending());
        assertEquals(2, w.booking.affected(w.desk, shift).size());
        var moved = w.booking.reschedule(w.desk, a, to(binh, WED, "08:00", 200_000));
        assertEquals(200_000, moved.price());
        assertEquals(0, moved.rescheduleCount());
        refused("HAS_APPOINTMENTS", () -> w.schedule.close(w.desk, shift));
        w.booking.cancel(w.desk, b, "Bác sĩ ốm", false);
        assertEquals(0, w.count("SELECT COUNT(*) FROM time_slots WHERE status = 'OPEN' AND shift_id = '" + shift + "'"), "khung của ca đang hủy không mở lại");
        w.schedule.close(w.desk, shift);
        assertEquals(0, w.count("SELECT COUNT(*) FROM time_slots WHERE shift_id = '" + shift + "'"));
    }

    @Test
    @DisplayName("QT-05, QT-08: không duyệt được lịch thuộc ca đang xử lý hủy")
    void cannotConfirmInResolvingShift() {
        w.rules(World::manualConfirm);
        String a = w.book(ha, an, WED, "08:00").appointment().id();
        w.schedule.cancel(w.admin, shift, null, "Ốm");
        refused("SHIFT_RESOLVING", () -> w.booking.confirm(w.desk, a));
    }

    @Test
    @DisplayName("TK-04: lịch của người khác trả về như không tồn tại")
    void ownership() {
        String a = w.book(ha, an, WED, "08:00").appointment().id();
        Actor minh = w.patient("Lê Minh", "0905550119");
        refused("NOT_FOUND", () -> w.booking.ticket(minh, a));
        refused("NOT_FOUND", () -> w.booking.cancelMine(minh, a, "x"));
        refused("NOT_FOUND", () -> w.booking.rescheduleMine(minh, a, to(null, WED, "09:00", 200_000)));
        refused("NOT_FOUND", () -> w.booking.book(minh, w.request(ha, an, WED, "09:00"), Ids.next()));
        refused("FORBIDDEN", () -> w.booking.confirm(ha, a));
    }

    @Test
    @DisplayName("QT-23, LH-05: nhắc 24 giờ đúng một lần, tính lại khi đổi giờ, lịch đặt sát ngày thì không nhắc")
    void reminders() {
        String a = w.book(ha, an, WED, "10:00").appointment().id();
        assertEquals(0, w.booking.remind());
        w.clock.at(WED.minusDays(1), "10:00");
        assertEquals(1, w.booking.remind());
        assertEquals(0, w.booking.remind());
        w.mails.dispatch();
        assertTrue(w.mailbox.sent.getLast().subject().startsWith("Nhắc lịch khám 10:00"));
        w.booking.rescheduleMine(ha, a, to(null, WED, "10:30", 200_000));
        assertEquals(0, w.booking.remind(), "vừa chọn giờ khi còn dưới 24 giờ");
        w.book(w.patient("Lê Minh", "0905550119"), an, WED, "08:00");
        assertEquals(0, w.booking.remind());
    }

    @Test
    @DisplayName("TD-03, TD-05, QT-23: đặt hộ khách không có email thì vào danh sách cần gọi; khách báo hủy thì hủy lịch")
    void phoneBookingAndCalls() {
        String p = w.patients.register(w.desk, new DeskPatient(new PatientForm("Trịnh Văn Sáu", MONDAY.minusYears(70), Gender.MALE, "0905550777", null, null, null), true, false, false)).id();
        var a = w.booking.bookByPhone(w.desk, new Book(p, w.khamNoi, an.id(), at(WED, "08:00"), null, 200_000L, null), Ids.next());
        assertEquals(CONFIRMED, a.status());
        w.clock.at(WED.minusDays(1), "08:00");
        w.booking.remind();
        var call = w.booking.calls(w.desk).getFirst();
        assertEquals("0905550777", call.appointment().patientPhone());
        w.booking.finishCall(w.desk, call.id(), CallResult.NO_ANSWER, null);
        assertEquals(1, w.booking.calls(w.desk).size(), "không nghe máy thì còn trong danh sách");
        w.booking.finishCall(w.desk, call.id(), CallResult.CANCELLED, "Đi công tác");
        assertEquals(0, w.booking.calls(w.desk).size());
        assertEquals(CancelBy.PATIENT, w.appointments.find(a.id()).orElseThrow().cancelBy());
        assertEquals(0, held());
    }

    @Test
    @DisplayName("QT-01b: hồ sơ đã rút đồng ý không đặt được; còn lịch thì không rút hay ẩn được")
    void consentGate() {
        String child = w.patients.add(ha, new vn.songtu.clinic.application.patient.in.PatientUseCases.AddProfile(
            new PatientForm("Bé Na", MONDAY.minusYears(3), Gender.FEMALE, null, null, null, "Hà"), vn.songtu.clinic.domain.patient.Relation.CHILD, true, false, false)).id();
        Book forChild = new Book(child, w.khamNoi, an.id(), at(WED, "08:00"), null, 200_000L, null);
        w.patients.changeConsent(ha, child, false);
        refused("CONSENT_WITHDRAWN", () -> w.booking.book(ha, forChild, Ids.next()));
        w.patients.changeConsent(ha, child, true);
        w.booking.book(ha, forChild, Ids.next());
        refused("HAS_APPOINTMENTS", () -> w.patients.changeConsent(ha, child, false));
        refused("HAS_APPOINTMENTS", () -> w.patients.hide(ha, child));
    }

    @Test
    @DisplayName("LH-03: lễ tân tìm lịch theo ngày, trạng thái, mã, điện thoại, tên không dấu")
    void deskSearch() {
        var a = w.book(ha, an, WED, "08:00").appointment();
        w.book(w.patient("Lê Minh", "0905550119"), an, WED, "09:00");
        assertEquals(2, w.booking.search(w.desk, WED, WED, null, null, 0, 50).total());
        assertEquals(1, w.booking.search(w.desk, null, null, null, a.code().toLowerCase(), 0, 50).total());
        assertEquals(1, w.booking.search(w.desk, WED, WED, CONFIRMED, "le minh", 0, 50).total());
        assertEquals(1, w.booking.search(w.desk, null, null, null, "0905 550 119", 0, 50).total());
        assertEquals(1, w.booking.search(w.desk, WED, WED, null, null, 1, 1).items().size());
        assertEquals(0, w.booking.search(w.desk, MONDAY, MONDAY, null, null, 0, 50).total());
    }

    private long quoted(Actor who, String id, World.Doctor d) {
        return w.booking.openings(who, id, WED, WED).stream().filter(o -> o.doctorId().equals(d.id())).findFirst().orElseThrow().price();
    }

    @Test
    @DisplayName("QT-27b: giá hiện ở màn hình đổi lịch luôn là giá máy chủ sẽ áp dụng, kể cả khi phòng khám vừa tăng giá hoặc hủy ca")
    void quotedPriceIsTheOneCharged() {
        w.shift(binh, w.p2, WED, "08:00", "11:00");
        String a = w.book(ha, an, WED, "08:00").appointment().id();
        var s = w.catalogStore.service(w.khamNoi).orElseThrow();
        w.catalog.saveService(w.admin, s.id(), new Service(s.id(), s.specialtyId(), null, s.name(), null, s.kind(), 300_000, s.durationMin(), false, List.of()));
        assertEquals(200_000, quoted(ha, a, an), "cùng bác sĩ thì giữ giá đã chốt");
        assertEquals(250_000, quoted(ha, a, binh));
        assertEquals(200_000, w.booking.rescheduleMine(ha, a, to(an, WED, "09:00", quoted(ha, a, an))).appointment().price());

        w.schedule.cancel(w.admin, shift, null, "Bác sĩ ốm");
        assertEquals(200_000, quoted(w.desk, a, binh), "phòng khám hủy ca thì khách không trả thêm");
        assertEquals(200_000, w.booking.reschedule(w.desk, a, to(binh, WED, "09:00", quoted(w.desk, a, binh))).price());
        refused("NOT_FOUND", () -> w.booking.openings(w.patient("Lê Minh", "0905550119"), a, WED, WED));
    }

    @Test
    @DisplayName("QT-30: dịch vụ vừa ngừng nhận khách thì không đặt mới được, nhưng lịch đã đặt vẫn đổi giờ được")
    void hiddenServiceKeepsOldBookings() {
        String a = w.book(ha, an, WED, "08:00").appointment().id();
        var s = w.catalogStore.service(w.khamNoi).orElseThrow();
        w.catalog.saveService(w.admin, s.id(), new Service(s.id(), s.specialtyId(), null, s.name(), null, s.kind(), s.price(), s.durationMin(), true, List.of()));
        assertTrue(w.schedule.availability(w.khamNoi, null, WED, WED, false).isEmpty());
        Actor minh = w.patient("Lê Minh", "0905550119");
        refused("NOT_OFFERED", () -> w.book(minh, an, WED, "09:00"));
        assertEquals(200_000, quoted(ha, a, an));
        assertEquals(at(WED, "09:30"), w.booking.rescheduleMine(ha, a, to(an, WED, "09:30", 200_000)).appointment().startAt());
    }

    @Test
    @DisplayName("TD-05: hai lễ tân cùng gọi một khách, người bấm sau không ghi đè kết quả đã có")
    void callResultIsFinal() {
        String p = w.walkInProfile("Trịnh Văn Sáu", 70);
        var a = w.booking.bookByPhone(w.desk, new Book(p, w.khamNoi, an.id(), at(WED, "08:00"), null, 200_000L, null), Ids.next());
        w.clock.at(WED.minusDays(1), "08:00");
        w.booking.remind();
        String call = w.booking.calls(w.desk).getFirst().id();
        w.booking.finishCall(w.desk, call, CallResult.COMING, null);
        refused("CALL_DONE", () -> w.booking.finishCall(w.desk, call, CallResult.CANCELLED, null));
        assertEquals(CONFIRMED, w.appointments.find(a.id()).orElseThrow().status());
    }
}
