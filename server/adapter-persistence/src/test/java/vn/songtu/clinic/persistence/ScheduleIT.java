package vn.songtu.clinic.persistence;

import static org.junit.jupiter.api.Assertions.*;
import static vn.songtu.clinic.persistence.World.MONDAY;
import static vn.songtu.clinic.persistence.World.at;
import static vn.songtu.clinic.persistence.World.refused;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.songtu.clinic.application.catalog.in.CatalogUseCases.DoctorFilter;
import vn.songtu.clinic.application.catalog.in.CatalogUseCases.Holiday;
import vn.songtu.clinic.application.catalog.in.CatalogUseCases.SaveStaff;
import vn.songtu.clinic.application.catalog.in.CatalogViews.*;
import vn.songtu.clinic.application.identity.User;
import vn.songtu.clinic.application.schedule.in.ScheduleUseCases.CreateShifts;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.domain.clinic.ClinicSettings;
import vn.songtu.clinic.domain.schedule.ShiftPlan;
import vn.songtu.clinic.domain.schedule.ShiftStatus;
import vn.songtu.clinic.domain.shared.BusinessException;

class ScheduleIT {

    private static final LocalDate TUESDAY = MONDAY.plusDays(1);
    private World w;
    private World.Doctor an;
    private World.Doctor binh;

    @BeforeEach
    void start() {
        w = new World();
        an = w.doctor("Đỗ Văn An");
        binh = w.doctor("Lê Thị Bình", new ServicePrice(w.khamNoi, 250_000L));
    }

    private ShiftPlan plan(World.Doctor d, String room, LocalDate from, LocalDate until, Set<DayOfWeek> days, String start, String end) {
        return new ShiftPlan(d.id(), room, from, until, days, LocalTime.parse(start), LocalTime.parse(end), 30, null);
    }

    @Test
    @DisplayName("DM-03: tìm bác sĩ không dấu, theo giá riêng, theo ngày còn trống")
    void searchDoctors() {
        w.shift(an, w.p1, TUESDAY, "08:00", "11:00");
        assertEquals(List.of("Đỗ Văn An"), names(new DoctorFilter("do van", null, null, null, null, null)));
        assertEquals(List.of("Lê Thị Bình"), names(new DoctorFilter(null, null, w.khamNoi, 240_000L, 260_000L, null)));
        assertEquals(List.of("Đỗ Văn An"), names(new DoctorFilter(null, null, null, null, null, TUESDAY)));
        assertEquals(List.of(), names(new DoctorFilter(null, w.nhi, null, null, null, null)));
        assertEquals(15, w.catalog.doctor(an.id()).yearsPractising());
    }

    private List<String> names(DoctorFilter f) { return w.catalog.doctors(f).stream().map(DoctorCard::fullName).toList(); }

    @Test
    @DisplayName("DM-01: gói khám phải có dịch vụ bên trong; tên không trùng; đổi giá để lại nhật ký")
    void services() {
        refused("INVALID", () -> w.service("Gói rỗng", w.noi, ServiceKind.PACKAGE, 1, 30));
        refused("INVALID", () -> w.service("Gói sai", w.noi, ServiceKind.PACKAGE, 1, 30, w.khamNoi));
        refused("NAME_TAKEN", () -> w.service("Khám nội", w.noi, ServiceKind.EXAM, 1, 30));
        refused("FORBIDDEN", () -> w.catalog.saveRoom(w.desk, null, new Room(null, "P9", "x", RoomKind.EXAM, false)));
        w.catalog.saveService(w.admin, w.khamNoi, new Service(null, w.noi, null, "Khám nội", null, ServiceKind.EXAM, 230_000, 30, false, List.of()));
        assertEquals(1, w.count("SELECT COUNT(*) FROM audit_logs WHERE action = 'SERVICE_PRICE_CHANGED' AND detail LIKE '%200000%' AND detail LIKE '%230000%'"));
    }

    @Test
    @DisplayName("DM-02: thuốc tìm được theo tên hoặc hoạt chất, không dấu")
    void medicines() {
        w.catalog.saveMedicine(w.admin, null, new Medicine(null, "Augmentin", "Amoxicillin + Acid clavulanic", "625 mg", "viên", "Uống", false));
        assertEquals(1, w.catalog.medicines(an.actor(), "amoxi").size());
        assertEquals(1, w.catalog.medicines(an.actor(), "AUG").size());
        refused("FORBIDDEN", () -> w.catalog.medicines(w.desk, ""));
    }

    @Test
    @DisplayName("CT-01, UC-07: lặp tuần xem trước ngày nghỉ và ngày trùng; bỏ ngày đó khi người dùng đồng ý")
    void recurringShifts() {
        w.schedule.addHoliday(w.admin, new Holiday(MONDAY.plusDays(9), "Nghỉ bù"));
        w.shift(an, w.p2, MONDAY.plusDays(2), "09:00", "10:00");
        var plan = plan(an, w.p1, TUESDAY, TUESDAY.plusWeeks(2), Set.of(DayOfWeek.WEDNESDAY), "08:00", "11:00");
        var days = w.schedule.preview(w.admin, plan);
        assertEquals(2, days.size());
        assertTrue(days.get(0).problem().contains("Bác sĩ đã có ca 09:00–10:00"));
        assertTrue(days.get(1).problem().contains("Nghỉ bù"));
        var longer = plan(an, w.p1, TUESDAY, TUESDAY.plusWeeks(3), Set.of(DayOfWeek.WEDNESDAY), "08:00", "11:00");
        refused("HAS_SKIPPED_DAYS", () -> w.schedule.create(w.admin, new CreateShifts(longer, true, false)));
        assertEquals(1, w.schedule.create(w.admin, new CreateShifts(longer, true, true)).size());
        assertEquals(6, w.count("SELECT COUNT(*) FROM time_slots WHERE start_at > '2027-01-15'"));
    }

    @Test
    @DisplayName("CT-03: không trùng bác sĩ, không trùng phòng; ca liền kề thì được")
    void noOverlap() {
        w.shift(an, w.p1, TUESDAY, "08:00", "11:00");
        refused("SHIFT_CONFLICT", () -> w.shift(an, w.p2, TUESDAY, "10:30", "12:00"));
        refused("SHIFT_CONFLICT", () -> w.shift(binh, w.p1, TUESDAY, "07:30", "08:30"));
        refused("SHIFT_CONFLICT", () -> w.shift(binh, w.p2, TUESDAY, "07:00", "08:30"));
        w.shift(an, w.p1, TUESDAY, "11:00", "12:00");
        w.shift(binh, w.p2, TUESDAY, "08:00", "11:00");
    }

    @Test
    @DisplayName("CT-03: hai người cùng xếp một phòng một lúc thì chỉ một ca được tạo")
    void concurrentPublish() throws Exception {
        try (var pool = Executors.newFixedThreadPool(8)) {
            List<Callable<Boolean>> jobs = java.util.stream.IntStream.range(0, 8).<Callable<Boolean>>mapToObj(i -> () -> {
                try {
                    w.shift(i % 2 == 0 ? an : binh, w.p1, TUESDAY, "08:00", "11:00");
                    return true;
                } catch (BusinessException e) {
                    return false;
                }
            }).toList();
            long won = 0;
            for (var f : pool.invokeAll(jobs)) if (f.get()) won++;
            assertEquals(1, won);
        }
        assertEquals(6, w.count("SELECT COUNT(*) FROM time_slots"));
    }

    @Test
    @DisplayName("CT-02: bác sĩ chỉ đăng ký cho mình, chủ phòng khám công bố thì mới có khung giờ")
    void doctorRequests() {
        var id = w.schedule.create(an.actor(), new CreateShifts(plan(binh, w.p1, TUESDAY, null, null, "08:00", "09:00"), true, false)).getFirst();
        assertEquals(0, w.count("SELECT COUNT(*) FROM time_slots"));
        assertEquals(1, w.schedule.list(an.actor(), TUESDAY, TUESDAY, null).size());
        assertEquals(0, w.schedule.list(binh.actor(), TUESDAY, TUESDAY, an.id()).size());
        refused("FORBIDDEN", () -> w.schedule.publish(an.actor(), id));
        refused("NOT_FOUND", () -> w.schedule.discard(binh.actor(), id));
        w.schedule.publish(w.admin, id);
        assertEquals(2, w.count("SELECT COUNT(*) FROM time_slots WHERE status = 'OPEN'"));
        refused("SHIFT_STATUS", () -> w.schedule.publish(w.admin, id));
    }

    @Test
    @DisplayName("QT-04, QT-10: khách phải đặt trước 2 giờ, lễ tân thì không; không quá 30 ngày")
    void availability() {
        w.shift(an, w.p1, MONDAY, "08:30", "11:30");
        w.shift(an, w.p1, MONDAY.plusDays(30), "08:00", "09:00");
        w.shift(an, w.p1, MONDAY.plusDays(31), "08:00", "09:00");
        var online = w.schedule.availability(w.khamNoi, null, MONDAY, MONDAY, false);
        assertEquals(List.of(at(MONDAY, "10:00"), at(MONDAY, "10:30"), at(MONDAY, "11:00")), online.getFirst().starts());
        assertEquals(200_000, online.getFirst().price());
        assertEquals(6, w.schedule.availability(w.khamNoi, null, MONDAY, MONDAY, true).getFirst().starts().size());
        assertEquals(1, w.schedule.availability(w.khamNoi, null, MONDAY.plusDays(30), MONDAY.plusDays(31), false).size());
        assertEquals(2, w.schedule.availability(w.goi, an.id(), MONDAY, MONDAY, false).getFirst().starts().size(), "gói 60 phút cần 2 khung");
        assertTrue(w.schedule.availability(w.goi, binh.id(), MONDAY, MONDAY, false).isEmpty());
        refused("INVALID", () -> w.schedule.availability(w.khamNoi, null, MONDAY, MONDAY.plusDays(63), false));
    }

    @Test
    @DisplayName("CT-04, QT-08: ca còn lịch thì khóa khung và chờ xử lý, hết lịch mới đóng được")
    void cancelWithAppointments() {
        String id = w.shift(an, w.p1, TUESDAY, "08:00", "11:00");
        w.pendingInShift = 2;
        var r = w.schedule.cancel(w.admin, id, null, "Bác sĩ ốm");
        assertEquals(ShiftStatus.RESOLVING, r.status());
        assertTrue(w.schedule.availability(w.khamNoi, null, TUESDAY, TUESDAY, false).isEmpty());
        refused("HAS_APPOINTMENTS", () -> w.schedule.close(w.desk, id));
        refused("SHIFT_CONFLICT", () -> w.shift(an, w.p1, TUESDAY, "08:00", "11:00"));
        w.pendingInShift = 0;
        w.schedule.close(w.desk, id);
        refused("SHIFT_STATUS", () -> w.schedule.close(w.desk, id));
    }

    @Test
    @DisplayName("QT-25: hủy xong thì xếp lại được ca khác cùng giờ")
    void slotsAreReusable() {
        String id = w.shift(an, w.p1, TUESDAY, "08:00", "11:00");
        assertEquals(ShiftStatus.CANCELLED, w.schedule.cancel(w.admin, id, null, "Đổi phòng").status());
        w.shift(an, w.p2, TUESDAY, "08:00", "11:00");
    }

    @Test
    @DisplayName("QT-08: rút ngắn ca chỉ bỏ phần sau; ca đang diễn ra thì bỏ từ bây giờ")
    void trim() {
        String id = w.shift(an, w.p1, TUESDAY, "08:00", "11:00");
        assertEquals(ShiftStatus.PUBLISHED, w.schedule.cancel(w.admin, id, at(TUESDAY, "10:00"), "Họp").status());
        assertEquals(4, w.count("SELECT COUNT(*) FROM time_slots"));
        w.clock.at(TUESDAY, "09:00");
        w.schedule.cancel(w.admin, id, null, "Ốm");
        assertEquals(2, w.count("SELECT COUNT(*) FROM time_slots"));
        assertEquals(at(TUESDAY, "09:00"), w.shiftStore.find(id).orElseThrow().endAt());
        refused("INVALID", () -> w.schedule.cancel(w.admin, id, at(TUESDAY, "10:00"), "Sai"));
    }

    @Test
    @DisplayName("QT-24: thêm ngày nghỉ vào ngày đã có ca thì các ca đó chuyển sang xử lý")
    void holidayTouchesShifts() {
        w.shift(an, w.p1, TUESDAY, "08:00", "11:00");
        w.shift(binh, w.p2, TUESDAY, "08:00", "11:00");
        w.pendingInShift = 1;
        assertEquals(2, w.schedule.addHoliday(w.admin, new Holiday(TUESDAY, "Tết")).size());
        assertEquals(2, w.count("SELECT COUNT(*) FROM shifts WHERE status = 'RESOLVING'"));
        w.schedule.removeHoliday(w.admin, TUESDAY);
        refused("NOT_FOUND", () -> w.schedule.removeHoliday(w.admin, TUESDAY));
    }

    @Test
    @DisplayName("QT-A1: khóa bác sĩ còn ca thì phải xử lý ca trước")
    void disableDoctor() {
        String id = w.shift(an, w.p1, TUESDAY, "08:00", "11:00");
        refused("HAS_SHIFTS", () -> w.catalog.setStaffActive(w.admin, an.actor().userId(), false));
        w.schedule.cancel(w.admin, id, null, "Nghỉ việc");
        w.catalog.setStaffActive(w.admin, an.actor().userId(), false);
        assertEquals(List.of("Lê Thị Bình"), names(new DoctorFilter(null, null, null, null, null, null)));
        w.catalog.setStaffActive(w.admin, an.actor().userId(), true);
        assertEquals(2, names(new DoctorFilter(null, null, null, null, null, null)).size());
    }

    @Test
    @DisplayName("QT-A1: tạo nhân viên thì gửi thư mời; gửi lại được khi chưa kích hoạt")
    void staff() {
        var s = w.catalog.createStaff(w.admin, new SaveStaff("Ngô Mai", "mai@songtu.test", "0901000200", Role.RECEPTIONIST, null));
        assertEquals(User.Status.INVITED, s.status());
        w.mails.dispatch();
        assertTrue(w.mailbox.lastTo("mai@songtu.test").contains("/dat-mat-khau#"));
        w.catalog.reinvite(w.admin, s.id());
        refused("EMAIL_TAKEN", () -> w.catalog.createStaff(w.admin, new SaveStaff("X", "mai@songtu.test", null, Role.RECEPTIONIST, null)));
        refused("INVALID", () -> w.catalog.createStaff(w.admin, new SaveStaff("X", "x@songtu.test", null, Role.PATIENT, null)));
        refused("INVALID", () -> w.catalog.createStaff(w.admin, new SaveStaff("X", "x@songtu.test", null, Role.DOCTOR, null)));
        assertEquals("Ngô Thị Mai", w.catalog.updateStaff(w.admin, s.id(), new SaveStaff("Ngô Thị Mai", null, "0901000200", null, null)).fullName());
        refused("ALREADY_ACTIVE", () -> w.catalog.reinvite(w.admin, an.actor().userId()));
    }

    @Test
    @DisplayName("QT-A2: đổi cấu hình có hiệu lực ngay, đọc lại đúng, có nhật ký")
    void settings() {
        ClinicSettings d = ClinicSettings.defaults();
        var r = d.rules();
        var changed = new ClinicSettings(d.info(), d.openingHours(), new ClinicSettings.Rules(false, 1, r.maxAheadDays(), 5, r.confirmHours(), r.noShowLimit(),
            r.cancelHours(), r.maxReschedules(), r.walkInLimit(), r.lateGraceMinutes(), r.earlyCheckInMinutes(), r.maxCalls(), r.maxProfiles()));
        w.catalog.saveSettings(w.admin, changed);
        assertEquals(changed, w.catalog.settings(w.admin));
        assertEquals(1, w.catalog.clinic().minLeadHours());
        refused("FORBIDDEN", () -> w.catalog.saveSettings(w.desk, changed));
        assertEquals(1, w.count("SELECT COUNT(*) FROM audit_logs WHERE action = 'SETTINGS_CHANGED'"));
    }

    @Test
    @DisplayName("TD-06: báo trễ chỉ do lễ tân hoặc đúng bác sĩ của ca")
    void delay() {
        String id = w.shift(an, w.p1, TUESDAY, "08:00", "11:00");
        w.schedule.delay(w.desk, id, 20);
        refused("NOT_FOUND", () -> w.schedule.delay(binh.actor(), id, 10));
        refused("INVALID", () -> w.schedule.delay(w.desk, id, 999));
        assertEquals(20, w.schedule.list(w.desk, TUESDAY, TUESDAY, null).getFirst().delayMin());
    }

    @Test
    @DisplayName("QT-31: chỉ xếp ca cho bác sĩ đang làm việc, vào phòng đang dùng; phòng còn ca thì chưa ngừng dùng được")
    void shiftNeedsActiveDoctorAndRoom() {
        refused("INVALID", () -> w.shift(new World.Doctor("khong-co", an.actor()), w.p1, TUESDAY, "08:00", "11:00"));
        refused("INVALID", () -> w.shift(an, "khong-co", TUESDAY, "08:00", "11:00"));
        w.catalog.setStaffActive(w.admin, binh.actor().userId(), false);
        refused("INVALID", () -> w.shift(binh, w.p1, TUESDAY, "08:00", "11:00"));
        String id = w.shift(an, w.p1, TUESDAY, "08:00", "11:00");
        Room hidden = new Room(w.p1, "P1", "Phòng khám 1", RoomKind.EXAM, true);
        refused("HAS_SHIFTS", () -> w.catalog.saveRoom(w.admin, w.p1, hidden));
        w.schedule.cancel(w.admin, id, null, "Sửa phòng");
        w.catalog.saveRoom(w.admin, w.p1, hidden);
        refused("INVALID", () -> w.shift(an, w.p1, TUESDAY, "08:00", "11:00"));
    }
}
