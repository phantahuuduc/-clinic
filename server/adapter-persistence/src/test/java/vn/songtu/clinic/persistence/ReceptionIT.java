package vn.songtu.clinic.persistence;

import static org.junit.jupiter.api.Assertions.*;
import static vn.songtu.clinic.persistence.World.MONDAY;
import static vn.songtu.clinic.persistence.World.at;
import static vn.songtu.clinic.persistence.World.refused;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.songtu.clinic.application.reception.in.ReceptionUseCases.CheckIn;
import vn.songtu.clinic.application.reception.in.ReceptionUseCases.WalkIn;
import vn.songtu.clinic.application.reception.in.ReceptionViews.QueueEntry;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.booking.in.BookingUseCases.Book;
import vn.songtu.clinic.domain.booking.AppointmentStatus;
import vn.songtu.clinic.domain.reception.PriorityReason;
import vn.songtu.clinic.domain.reception.TicketStatus;
import vn.songtu.clinic.domain.shared.BusinessException;
import vn.songtu.clinic.domain.shared.Ids;

class ReceptionIT {

    private static final CheckIn PLAIN = new CheckIn(null, null, null, null, null);
    private World w;
    private World.Doctor an;
    private World.Doctor binh;
    private String shift;

    @BeforeEach
    void start() {
        w = new World(); // thứ hai 08:00
        an = w.doctor("Đỗ Văn An");
        binh = w.doctor("Lê Thị Bình");
        shift = w.shift(an, w.p1, MONDAY, "08:30", "11:30");
    }

    /** Lễ tân đặt hộ cho hồ sơ mới. */
    private String booked(String name, String time) {
        return w.booking.bookByPhone(w.desk, new Book(w.walkInProfile(name, 30), w.khamNoi, an.id(), at(MONDAY, time), null, 200_000L, null), Ids.next()).id();
    }

    private QueueEntry checkIn(String appointmentId) { return w.reception.checkIn(w.desk, appointmentId, PLAIN); }

    private QueueEntry walkIn(String name, boolean overbook) {
        return w.reception.walkIn(w.desk, new WalkIn(w.walkInProfile(name, 30), w.khamNoi, null, null, PLAIN, overbook), Ids.next());
    }

    private List<String> line() { return w.reception.myQueue(an.actor()).stream().filter(e -> e.status() == TicketStatus.WAITING).map(QueueEntry::patientName).toList(); }

    @Test
    @DisplayName("QT-09, TD-01, UC-03: tra bằng QR, mã hẹn hoặc số điện thoại; tiếp đón cấp số một lần")
    void checkInOnce() {
        Actor ha = w.patient("Nguyễn Thu Hà", "0905550118");
        var t = w.book(ha, an, MONDAY, "10:00");
        assertEquals(1, w.reception.lookup(w.desk, t.qr(), null).size());
        assertEquals(1, w.reception.lookup(w.desk, null, t.appointment().code().toLowerCase()).size());
        var found = w.reception.lookup(w.desk, null, "0905 550 118").getFirst();
        assertEquals("TOO_EARLY", found.problemCode());
        assertEquals("Tiếp đón được từ 09:00.", found.problem());
        assertEquals(List.of("identityNo", "address"), found.missing());
        refused("NOT_FOUND", () -> w.reception.lookup(w.desk, "token-la", null));
        refused("FORBIDDEN", () -> w.reception.lookup(ha, t.qr(), null));
        refused("TOO_EARLY", () -> checkIn(t.appointment().id()));

        w.clock.at(MONDAY, "09:00");
        var q = w.reception.checkIn(w.desk, t.appointment().id(), new CheckIn("079190001234", "12 Lê Lợi", null, null, null));
        assertEquals("P1-01", q.label());
        assertEquals("P1-01", checkIn(t.appointment().id()).label(), "bấm lại không cấp số mới");
        assertEquals("1234", w.patients.mine(ha).getFirst().identityLast4());
        assertEquals(List.of("checkedIn"), w.visitLog);
        var card = w.booking.ticket(ha, t.appointment().id());
        assertEquals("P1-01", card.queue().label());
        assertFalse(card.canCancel());
    }

    @Test
    @DisplayName("UC-03: sai ngày, đã hủy, chưa duyệt đều nêu rõ lý do")
    void checkInProblems() {
        w.shift(an, w.p1, MONDAY.plusDays(1), "08:00", "10:00");
        String tomorrow = w.booking.bookByPhone(w.desk, new Book(w.walkInProfile("Mai", 30), w.khamNoi, an.id(), at(MONDAY.plusDays(1), "08:00"), null, 200_000L, null), Ids.next()).id();
        refused("WRONG_DAY", () -> checkIn(tomorrow));
        String gone = booked("Bỏ", "09:00");
        w.booking.cancel(w.desk, gone, "Khách bận", true);
        refused("WRONG_STATUS", () -> checkIn(gone));
        w.rules(World::manualConfirm);
        Actor ha = w.patient("Nguyễn Thu Hà", "0905550118");
        String pending = w.book(ha, an, MONDAY, "10:30").appointment().id();
        w.clock.at(MONDAY, "09:20");
        refused("NOT_CONFIRMED", () -> checkIn(pending));
    }

    @Test
    @DisplayName("QT-11, TD-04: đúng hẹn xếp theo giờ hẹn, trễ 16 phút xếp theo giờ đến")
    void callingOrder() {
        String a = booked("Anh", "08:30");
        String b = booked("Bảo", "09:00");
        String c = booked("Chi", "09:30");
        w.clock.at(MONDAY, "08:40");
        checkIn(c);
        checkIn(b);
        assertEquals(List.of("Bảo", "Chi"), line());
        w.clock.at(MONDAY, "08:46");
        checkIn(a);
        assertEquals(List.of("Anh", "Bảo", "Chi"), line(), "08:46 vẫn trước mốc 09:00 của Bảo");
        assertEquals(at(MONDAY, "08:46"), w.reception.myQueue(an.actor()).getFirst().orderAt());
    }

    @Test
    @DisplayName("QT-10, TD-02: vãng lai lấy khung trống gần nhất, kể cả khung đang chạy; hết khung thì chèn tối đa 4")
    void walkIns() {
        w.clock.at(MONDAY, "08:40");
        assertEquals(at(MONDAY, "08:30"), walkIn("Một", false).startAt());
        for (int i = 0; i < 5; i++) walkIn("Khách " + (char) ('A' + i), false);
        refused("NO_SLOT", () -> walkIn("Bảy", false));
        for (int i = 0; i < 4; i++) assertTrue(walkIn("Chèn " + (char) ('A' + i), true).overbook());
        refused("SHIFT_FULL", () -> walkIn("Quá", true));
        assertEquals("Chèn D", line().getLast());
        assertEquals("P1-10", w.reception.myQueue(an.actor()).getLast().label());
    }

    @Test
    @DisplayName("QT-10: hai quầy cùng chèn một lúc không vượt hạn mức và không trùng số")
    void concurrentOverbooking() throws Exception {
        w.clock.at(MONDAY, "11:10");
        walkIn("Cuối", false);
        List<String> people = IntStream.range(0, 12).mapToObj(i -> w.walkInProfile("Đông " + (char) ('A' + i), 30)).toList();
        int admitted = 0;
        try (var pool = Executors.newFixedThreadPool(12)) {
            List<Callable<Boolean>> jobs = people.stream().<Callable<Boolean>>map(p -> () -> {
                try {
                    w.reception.walkIn(w.desk, new WalkIn(p, w.khamNoi, null, null, PLAIN, true), Ids.next());
                    return true;
                } catch (BusinessException e) {
                    assertEquals("SHIFT_FULL", e.code());
                    return false;
                }
            }).toList();
            for (var f : pool.invokeAll(jobs)) if (f.get()) admitted++;
        }
        assertEquals(4, admitted);
        assertEquals(5, w.count("SELECT COUNT(DISTINCT number) FROM queue_tickets"));
    }

    @Test
    @DisplayName("UC-04: khách đã có lịch hôm nay thì tiếp đón lịch đó, không tạo lượt thứ hai")
    void walkInWithExistingVisit() {
        w.clock.at(MONDAY, "08:40");
        String p = w.walkInProfile("Một", 30);
        WalkIn cmd = new WalkIn(p, w.khamNoi, null, null, PLAIN, false);
        var first = w.reception.walkIn(w.desk, cmd, "k1");
        assertEquals(first.id(), w.reception.walkIn(w.desk, cmd, "k1").id());
        refused("OVERLAP", () -> w.reception.walkIn(w.desk, cmd, "k2"));
    }

    @Test
    @DisplayName("KB-01, QT-12: gọi đủ 3 lần mới bỏ qua được; quay lại đứng sau người kế tiếp")
    void callSkipReturn() {
        String a = booked("Anh", "08:30");
        checkIn(a);
        checkIn(booked("Bảo", "09:00"));
        w.clock.at(MONDAY, "08:35");
        String chi = booked("Chi", "09:30");
        checkIn(chi);
        var called = w.reception.callNext(an.actor());
        assertEquals("Anh", called.patientName());
        refused("HAS_CALLED", () -> w.reception.callNext(an.actor()));
        refused("CALL_MORE", () -> w.reception.skip(an.actor(), called.id()));
        w.reception.callAgain(an.actor(), called.id());
        assertEquals(3, w.reception.callAgain(an.actor(), called.id()).callCount());
        refused("CALL_LIMIT", () -> w.reception.callAgain(an.actor(), called.id()));
        refused("NOT_FOUND", () -> w.reception.skip(binh.actor(), called.id()));
        w.reception.skip(an.actor(), called.id());
        w.reception.comeBack(w.desk, called.id());
        assertEquals(List.of("Bảo", "Anh", "Chi"), line());
    }

    @Test
    @DisplayName("KB-01, KB-03: không gọi người mới khi đang khám dở, trừ khi khách kia đang chờ kết quả")
    void oneOpenExam() {
        checkIn(booked("Anh", "08:30"));
        checkIn(booked("Bảo", "09:00"));
        w.clock.at(MONDAY, "08:32");
        checkIn(booked("Chi", "09:30"));
        var first = w.reception.callNext(an.actor());
        assertEquals(AppointmentStatus.IN_PROGRESS, w.reception.start(an.actor(), first.id()).appointmentStatus());
        refused("HAS_OPEN_EXAM", () -> w.reception.callNext(an.actor()));
        w.reception.awaitResult(an.actor(), first.id());
        w.reception.start(an.actor(), w.reception.callNext(an.actor()).id());
        w.reception.resultReady(w.desk, first.id());
        assertEquals(List.of("Chi", "Anh"), line());
        assertEquals(List.of("checkedIn", "checkedIn", "checkedIn", "started", "started"), w.visitLog);
    }

    @Test
    @DisplayName("KB-01: hai màn hình cùng bấm gọi thì chỉ một khách được gọi")
    void concurrentCallNext() throws Exception {
        checkIn(booked("Anh", "08:30"));
        checkIn(booked("Bảo", "09:00"));
        try (var pool = Executors.newFixedThreadPool(6)) {
            List<Callable<String>> jobs = java.util.Collections.nCopies(6, () -> {
                try {
                    return w.reception.callNext(an.actor()).patientName();
                } catch (BusinessException e) {
                    return e.code();
                }
            });
            List<String> got = new java.util.ArrayList<>();
            for (var f : pool.invokeAll(jobs)) got.add(f.get());
            assertEquals(1, got.stream().filter("Anh"::equals).count());
            assertEquals(5, got.stream().filter("HAS_CALLED"::equals).count());
        }
    }

    @Test
    @DisplayName("QT-13: ưu tiên lên đầu hàng, phải khớp tuổi, có nhật ký")
    void priority() {
        checkIn(booked("Anh", "08:30"));
        var b = checkIn(booked("Bảo", "09:00"));
        refused("PRIORITY_MISMATCH", () -> w.reception.prioritise(w.desk, b.id(), PriorityReason.UNDER_6));
        w.reception.prioritise(w.desk, b.id(), PriorityReason.PREGNANT);
        assertEquals(List.of("Bảo", "Anh"), line());
        w.reception.prioritise(w.desk, b.id(), null);
        assertEquals(List.of("Anh", "Bảo"), line());
        assertEquals(1, w.count("SELECT COUNT(*) FROM audit_logs WHERE action = 'PRIORITY_SET' AND detail LIKE '%PREGNANT%'"));
    }

    @Test
    @DisplayName("QT-26, TD-07: bác sĩ nghỉ giữa ca, khách đang chờ được chuyển phòng, giữ giá và mốc thứ tự, ca đóng được")
    void transfer() {
        var a = checkIn(booked("Anh", "08:30"));
        String other = w.shift(binh, w.p2, MONDAY, "08:30", "11:30");
        assertEquals(1, w.schedule.cancel(w.admin, shift, null, "Ốm").pending());
        var moved = w.reception.transfer(w.desk, a.id(), other);
        assertEquals("P2-01", moved.label());
        assertEquals("Lê Thị Bình", moved.doctorName());
        assertEquals(a.orderAt(), moved.orderAt());
        assertEquals(200_000, w.appointments.find(a.appointmentId()).orElseThrow().price());
        w.schedule.close(w.desk, shift);
        refused("SAME_SHIFT", () -> w.reception.transfer(w.desk, a.id(), other));
    }

    @Test
    @DisplayName("QT-12, QT-12b: khách bỏ về; phiếu bỏ qua tự đóng sau ca 30 phút; phiếu sót qua đêm vào danh sách cần gọi")
    void abandonment() {
        var a = checkIn(booked("Anh", "08:30"));
        var b = checkIn(booked("Bảo", "09:00"));
        w.clock.at(MONDAY, "08:32");
        checkIn(booked("Chi", "09:30"));
        w.reception.leave(w.desk, a.id(), "Có việc gấp");
        assertEquals(List.of("Bảo", "Chi"), line());
        w.reception.callNext(an.actor());
        w.reception.callAgain(an.actor(), b.id());
        w.reception.callAgain(an.actor(), b.id());
        w.reception.skip(an.actor(), b.id());
        w.clock.at(MONDAY, "11:59");
        assertEquals(0, w.reception.closeAbandoned());
        w.clock.at(MONDAY, "12:00");
        assertEquals(1, w.reception.closeAbandoned());
        assertEquals(0, w.booking.calls(w.desk).size());
        w.clock.at(MONDAY.plusDays(1), "00:10");
        assertEquals(1, w.reception.closeAbandoned());
        assertEquals("NOT_SEEN", w.booking.calls(w.desk).getFirst().reason());
        assertEquals(3, w.count("SELECT COUNT(*) FROM appointments WHERE status = 'CANCELLED'"));
        assertEquals(3, w.visitLog.stream().filter("abandoned"::equals).count());
    }

    @Test
    @DisplayName("TD-08, LH-07: màn hình khu chờ chỉ có số; thẻ hẹn cho biết còn mấy người trước")
    void boardAndPosition() {
        Actor ha = w.patient("Nguyễn Thu Hà", "0905550118");
        String mine = w.book(ha, an, MONDAY, "10:00").appointment().id();
        checkIn(booked("Anh", "08:30"));
        checkIn(booked("Bảo", "09:00"));
        w.clock.at(MONDAY, "09:00");
        checkIn(mine);
        assertEquals(2, w.booking.ticket(ha, mine).queue().ahead());
        w.reception.callNext(an.actor());
        assertEquals(1, w.booking.ticket(ha, mine).queue().ahead());
        var room = w.reception.board().getFirst();
        assertEquals("P1-01", room.current());
        assertEquals(List.of("P1-02", "P1-03"), room.next());
        w.schedule.delay(w.desk, shift, 25);
        assertEquals(25, w.booking.ticket(ha, mine).queue().delayMin());
        assertEquals(1, w.reception.queues(w.admin).size());
    }

    @Test
    @DisplayName("QT-08b: bác sĩ về giữa ca, khách quá giờ hẹn mà còn ngồi chờ vẫn nằm trong danh sách phải xử lý")
    void lateWaitingPatientIsNotForgotten() {
        w.shift(binh, w.p2, MONDAY, "08:30", "11:30");
        String a = booked("Phạm Chờ Lâu", "08:30");
        w.clock.at(MONDAY, "08:30");
        QueueEntry q = checkIn(a);
        w.clock.at(MONDAY, "09:40");
        assertEquals(1, w.schedule.cancel(w.admin, shift, null, "Bác sĩ có việc gấp").pending());
        assertEquals(List.of(a), w.booking.affected(w.desk, shift).stream().map(x -> x.id()).toList());
        refused("HAS_APPOINTMENTS", () -> w.schedule.close(w.desk, shift));
        String other = w.reception.queues(w.desk).stream().flatMap(r -> r.shifts().stream()).filter(s -> !s.shiftId().equals(shift)).findFirst().orElseThrow().shiftId();
        w.reception.transfer(w.desk, q.id(), other);
        w.schedule.close(w.desk, shift);
    }
}
