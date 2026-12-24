package vn.songtu.clinic.application.schedule;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import vn.songtu.clinic.application.catalog.in.CatalogUseCases.DoctorFilter;
import vn.songtu.clinic.application.catalog.in.CatalogUseCases.Holiday;
import vn.songtu.clinic.application.catalog.in.CatalogViews.DoctorCard;
import vn.songtu.clinic.application.catalog.in.CatalogViews.OfferedService;
import vn.songtu.clinic.application.catalog.in.CatalogViews.Service;
import vn.songtu.clinic.application.catalog.out.CatalogStore;
import vn.songtu.clinic.application.clinic.out.SettingsStore;
import vn.songtu.clinic.application.schedule.in.ScheduleUseCases;
import vn.songtu.clinic.application.schedule.out.ShiftAppointments;
import vn.songtu.clinic.application.schedule.out.ShiftStore;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.application.shared.out.AuditTrail;
import vn.songtu.clinic.application.shared.out.UnitOfWork;
import vn.songtu.clinic.domain.clinic.ClinicSettings;
import vn.songtu.clinic.domain.schedule.ShiftPlan;
import vn.songtu.clinic.domain.schedule.ShiftStatus;
import vn.songtu.clinic.domain.schedule.Slots;
import vn.songtu.clinic.domain.shared.BusinessException;
import vn.songtu.clinic.domain.shared.Checks;
import vn.songtu.clinic.domain.shared.Ids;
import vn.songtu.clinic.domain.shared.Text;
import vn.songtu.clinic.domain.shared.VnTime;

public final class ScheduleService implements ScheduleUseCases {

    private static final int MAX_RANGE_DAYS = 62;

    private final ShiftStore shifts;
    private final ShiftAppointments appointments;
    private final CatalogStore catalog;
    private final SettingsStore settings;
    private final AuditTrail audit;
    private final UnitOfWork tx;
    private final Clock clock;

    public ScheduleService(ShiftStore shifts, ShiftAppointments appointments, CatalogStore catalog, SettingsStore settings, AuditTrail audit,
                           UnitOfWork tx, Clock clock) {
        this.shifts = shifts;
        this.appointments = appointments;
        this.catalog = catalog;
        this.settings = settings;
        this.audit = audit;
        this.tx = tx;
        this.clock = clock;
    }

    @Override
    public List<PlannedDay> preview(Actor actor, ShiftPlan raw) {
        ShiftPlan plan = authorised(actor, raw);
        plan.check(today());
        return plan(plan);
    }

    @Override
    public List<String> create(Actor actor, CreateShifts command) {
        ShiftPlan plan = authorised(actor, command.plan());
        plan.check(today());
        boolean publish = command.publish() && actor.role() == Role.ADMIN; // CT-02: bác sĩ chỉ đăng ký, chủ phòng khám công bố
        return tx.call(() -> {
            shifts.lockDoctorAndRoom(plan.doctorId(), plan.roomId());
            List<PlannedDay> days = plan(plan);
            List<PlannedDay> skipped = days.stream().filter(d -> d.problem() != null).toList();
            if (skipped.size() == days.size()) {
                throw BusinessException.conflict("SHIFT_CONFLICT", days.isEmpty() ? "Không có ngày nào khớp với các thứ đã chọn." : skipped.getFirst().problem(), Map.of("days", days));
            }
            if (!skipped.isEmpty() && !command.acceptSkipped()) {
                throw BusinessException.conflict("HAS_SKIPPED_DAYS", skipped.size() + " ngày không xếp được. Xem lại rồi xác nhận bỏ các ngày này.", Map.of("days", days));
            }
            String series = days.size() > 1 ? Ids.next() : null;
            int walkIn = plan.walkInLimit() == null ? settings.load().rules().walkInLimit() : plan.walkInLimit();
            List<String> ids = new ArrayList<>();
            for (PlannedDay d : days) {
                if (d.problem() != null) continue;
                Shift s = new Shift(Ids.next(), plan.doctorId(), plan.roomId(), d.date(), VnTime.at(d.date(), plan.start()), VnTime.at(d.date(), plan.end()),
                    plan.slotMinutes(), walkIn, publish ? ShiftStatus.PUBLISHED : ShiftStatus.DRAFT, series, 0, null, null);
                shifts.insert(s);
                if (publish) shifts.insertSlots(s, Slots.starts(s.startAt(), s.endAt(), s.slotMin()));
                ids.add(s.id());
            }
            audit.record(actor, publish ? "SHIFTS_PUBLISHED" : "SHIFTS_DRAFTED", "shift", ids.getFirst(), Map.of("count", ids.size(), "doctorId", plan.doctorId()));
            return ids;
        });
    }

    @Override
    public void publish(Actor actor, String shiftId) {
        actor.must(Role.ADMIN);
        tx.run(() -> {
            Shift s = locked(shiftId);
            if (s.status() != ShiftStatus.DRAFT) throw wrongStatus(s);
            if (!s.startAt().isAfter(clock.instant())) throw BusinessException.conflict("SHIFT_PAST", "Ca này đã qua giờ bắt đầu.");
            shifts.lockDoctorAndRoom(s.doctorId(), s.roomId());
            String problem = problem(s.doctorId(), s.roomId(), s.workDate(), s.startAt(), s.endAt(), s.id());
            if (problem != null) throw BusinessException.conflict("SHIFT_CONFLICT", problem);
            shifts.changeStatus(shiftId, ShiftStatus.DRAFT, ShiftStatus.PUBLISHED);
            shifts.insertSlots(s, Slots.starts(s.startAt(), s.endAt(), s.slotMin()));
            audit.record(actor, "SHIFTS_PUBLISHED", "shift", shiftId, Map.of("count", 1, "doctorId", s.doctorId()));
        });
    }

    @Override
    public void discard(Actor actor, String shiftId) {
        actor.must(Role.ADMIN, Role.DOCTOR);
        tx.run(() -> {
            Shift s = locked(shiftId);
            if (actor.role() == Role.DOCTOR && !s.doctorId().equals(doctorOf(actor))) throw BusinessException.notFound("ca trực");
            if (s.status() != ShiftStatus.DRAFT) throw wrongStatus(s);
            shifts.delete(shiftId);
        });
    }

    /** QT-08. Khung trống bị khóa ngay; còn lịch thì ca chờ ở Đang xử lý, không còn thì đóng luôn. */
    @Override
    public CancelResult cancel(Actor actor, String shiftId, Instant from, String reason) {
        actor.must(Role.ADMIN);
        new Checks().text(reason, "reason", "Lý do", 200).done();
        return tx.call(() -> beginCancel(actor, locked(shiftId), from, Text.clean(reason)));
    }

    private CancelResult beginCancel(Actor actor, Shift s, Instant from, String reason) {
        if (s.status() != ShiftStatus.PUBLISHED) throw wrongStatus(s);
        // Ca đã bắt đầu thì không hủy được phần đã qua: hủy cả ca lúc này nghĩa là bỏ từ bây giờ trở đi.
        Instant cut = max(from == null ? s.startAt() : from, clock.instant().isAfter(s.startAt()) ? clock.instant() : s.startAt());
        if (!cut.isBefore(s.endAt())) throw BusinessException.invalid("INVALID", "Mốc rút ngắn phải nằm trong ca.");
        shifts.changeStatus(s.id(), ShiftStatus.PUBLISHED, ShiftStatus.RESOLVING);
        shifts.beginCut(s.id(), cut, reason);
        shifts.blockOpenSlots(s.id(), cut);
        audit.record(actor, "SHIFT_CANCEL_STARTED", "shift", s.id(), Map.of("from", cut.toString(), "reason", reason));
        int pending = appointments.active(s.id(), cut);
        if (pending > 0) return new CancelResult(s.id(), ShiftStatus.RESOLVING, pending);
        return new CancelResult(s.id(), finish(actor, locked(s.id())), 0);
    }

    @Override
    public void close(Actor actor, String shiftId) {
        actor.must(Role.ADMIN, Role.RECEPTIONIST);
        tx.run(() -> {
            Shift s = locked(shiftId);
            if (s.status() != ShiftStatus.RESOLVING) throw wrongStatus(s);
            int pending = appointments.active(shiftId, s.cutFrom());
            if (pending > 0) {
                throw BusinessException.conflict("HAS_APPOINTMENTS", "Còn " + pending + " lịch chưa được chuyển hoặc hủy.", Map.of("pending", pending));
            }
            finish(actor, s);
        });
    }

    /** QT-25: xóa khung của phần bị bỏ để bác sĩ và phòng xếp được ca khác cùng giờ. */
    private ShiftStatus finish(Actor actor, Shift s) {
        shifts.deleteSlots(s.id(), s.cutFrom());
        boolean whole = !s.cutFrom().isAfter(s.startAt());
        ShiftStatus end = whole ? ShiftStatus.CANCELLED : ShiftStatus.PUBLISHED;
        shifts.changeStatus(s.id(), ShiftStatus.RESOLVING, end);
        if (!whole) shifts.finishTrim(s.id(), s.cutFrom());
        audit.record(actor, whole ? "SHIFT_CANCELLED" : "SHIFT_TRIMMED", "shift", s.id(), Map.of());
        return end;
    }

    @Override
    public void delay(Actor actor, String shiftId, int minutes) {
        actor.must(Role.RECEPTIONIST, Role.DOCTOR);
        new Checks().that(minutes >= 0 && minutes <= 240, "minutes", "Số phút trễ từ 0 đến 240.").done();
        tx.run(() -> {
            Shift s = locked(shiftId);
            if (actor.role() == Role.DOCTOR && !s.doctorId().equals(doctorOf(actor))) throw BusinessException.notFound("ca trực");
            if (s.status() != ShiftStatus.PUBLISHED && s.status() != ShiftStatus.RESOLVING) throw wrongStatus(s);
            shifts.setDelay(shiftId, minutes);
            audit.record(actor, "SHIFT_DELAYED", "shift", shiftId, Map.of("minutes", minutes));
        });
    }

    @Override
    public List<ShiftView> list(Actor actor, LocalDate from, LocalDate to, String doctorId) {
        actor.must(Role.ADMIN, Role.RECEPTIONIST, Role.DOCTOR);
        range(from, to);
        return shifts.list(from, to, actor.role() == Role.DOCTOR ? doctorOf(actor) : doctorId);
    }

    @Override
    public List<CancelResult> addHoliday(Actor actor, Holiday h) {
        actor.must(Role.ADMIN);
        new Checks().that(h.day() != null && !h.day().isBefore(today()), "day", "Ngày nghỉ không được ở quá khứ.").text(h.name(), "name", "Tên ngày nghỉ", 100).done();
        return tx.call(() -> {
            shifts.saveHoliday(new Holiday(h.day(), Text.clean(h.name())));
            audit.record(actor, "HOLIDAY_ADDED", "holiday", h.day().toString(), Map.of());
            return shifts.publishedOn(h.day()).stream().map(s -> beginCancel(actor, locked(s.id()), null, "Nghỉ " + Text.clean(h.name()))).toList();
        });
    }

    @Override
    public void removeHoliday(Actor actor, LocalDate day) {
        actor.must(Role.ADMIN);
        tx.run(() -> {
            if (!shifts.deleteHoliday(day)) throw BusinessException.notFound("ngày nghỉ");
            audit.record(actor, "HOLIDAY_REMOVED", "holiday", day.toString(), Map.of());
        });
    }

    @Override
    public List<Availability> availability(String serviceId, String doctorId, LocalDate from, LocalDate to, boolean desk) {
        range(from, to);
        ClinicSettings.Rules rules = settings.load().rules();
        Instant now = clock.instant();
        Instant earliest = desk ? now : now.plus(Duration.ofHours(rules.minLeadHours()));
        LocalDate lastDay = today().plusDays(rules.maxAheadDays());
        Instant start = max(VnTime.startOf(from), earliest);
        Instant end = VnTime.startOf((desk || to.isBefore(lastDay) ? to : lastDay).plusDays(1));
        if (!start.isBefore(end)) return List.of();
        List<ShiftStore.OpenSlot> open = shifts.openSlots(serviceId, doctorId, start, end);

        List<Availability> out = new ArrayList<>();
        for (DoctorCard doctor : catalog.doctors(new DoctorFilter("", null, serviceId, null, null, null), today().getYear())) {
            if (doctorId != null && !doctorId.equals(doctor.id())) continue;
            OfferedService offer = doctor.services().stream().filter(s -> s.serviceId().equals(serviceId)).findFirst().orElse(null);
            if (offer == null) continue;
            out.addAll(starts(doctor, open, offer.price(), offer.durationMin()));
        }
        if (out.isEmpty() && doctorId != null) { // QT-30: dịch vụ đã ẩn, lịch đặt từ trước vẫn cần thấy giờ trống để đổi
            catalog.service(serviceId).filter(Service::hidden).ifPresent(s -> catalog.doctor(doctorId, today().getYear())
                .ifPresent(d -> out.addAll(starts(d, open, s.price(), s.durationMin()))));
        }
        return out;
    }

    private static List<Availability> starts(DoctorCard doctor, List<ShiftStore.OpenSlot> open, long price, int minutes) {
        Map<LocalDate, List<Instant>> byDay = new TreeMap<>();
        for (List<Slots.Slot> run : Slots.runs(open.stream().filter(s -> s.doctorId().equals(doctor.id())).map(ShiftStore.OpenSlot::toSlot).toList(), minutes)) {
            Instant t = run.getFirst().startAt();
            byDay.computeIfAbsent(VnTime.date(t), d -> new ArrayList<>()).add(t);
        }
        return byDay.entrySet().stream().map(e -> new Availability(doctor.id(), doctor.fullName(), e.getKey(), price, e.getValue())).toList();
    }

    private List<PlannedDay> plan(ShiftPlan p) {
        Map<LocalDate, PlannedDay> out = new LinkedHashMap<>();
        for (LocalDate d : p.dates()) {
            Instant start = VnTime.at(d, p.start());
            Instant end = VnTime.at(d, p.end());
            String problem = p.outsideOpeningHours(settings.load(), d);
            if (problem == null && !start.isAfter(clock.instant())) problem = "Đã qua giờ bắt đầu ca.";
            if (problem == null) problem = problem(p.doctorId(), p.roomId(), d, start, end, "");
            int slots = Slots.starts(start, end, p.slotMinutes()).size();
            if (problem == null && slots == 0) problem = "Ca ngắn hơn một khung giờ.";
            out.put(d, new PlannedDay(d, slots, problem));
        }
        return List.copyOf(out.values());
    }

    /** CT-03: không trùng bác sĩ, không trùng phòng, không rơi vào ngày nghỉ. */
    private String problem(String doctorId, String roomId, LocalDate date, Instant start, Instant end, String exceptId) {
        Holiday h = shifts.holiday(date).orElse(null);
        if (h != null) return "Ngày nghỉ: " + h.name() + ".";
        List<Shift> clash = shifts.overlapping(doctorId, roomId, start, end, exceptId);
        if (clash.isEmpty()) return null;
        Shift c = clash.getFirst();
        return (c.doctorId().equals(doctorId) ? "Bác sĩ" : "Phòng") + " đã có ca " + VnTime.time(c.startAt()) + "–" + VnTime.time(c.endAt()) + " ngày này.";
    }

    private ShiftPlan authorised(Actor actor, ShiftPlan p) {
        if (p == null) throw BusinessException.invalid("INVALID", "Thiếu thông tin ca trực.");
        if (actor.must(Role.ADMIN, Role.DOCTOR).role() == Role.ADMIN) return usable(p);
        return usable(new ShiftPlan(doctorOf(actor), p.roomId(), p.from(), p.until(), p.weekdays(), p.start(), p.end(), p.slotMinutes(), null));
    }

    /** QT-31: chỉ xếp ca cho bác sĩ đang làm việc, vào phòng đang dùng. */
    private ShiftPlan usable(ShiftPlan p) {
        new Checks().that(p.doctorId() != null && catalog.doctor(p.doctorId(), today().getYear()).isPresent(), "doctorId", "Chọn bác sĩ đang làm việc.")
            .that(catalog.rooms().stream().anyMatch(r -> r.id().equals(p.roomId()) && !r.hidden()), "roomId", "Chọn phòng đang dùng.").done();
        return p;
    }

    private String doctorOf(Actor actor) { return catalog.doctorIdOf(actor.userId()).orElseThrow(() -> BusinessException.notFound("bác sĩ")); }

    private Shift locked(String id) { return shifts.lock(id).orElseThrow(() -> BusinessException.notFound("ca trực")); }

    private static BusinessException wrongStatus(Shift s) {
        return BusinessException.conflict("SHIFT_STATUS", "Ca trực đang ở trạng thái khác, tải lại trang để xem.", Map.of("status", s.status().name()));
    }

    private static void range(LocalDate from, LocalDate to) {
        if (from == null || to == null || to.isBefore(from) || from.plusDays(MAX_RANGE_DAYS).isBefore(to)) {
            throw BusinessException.invalid("INVALID", "Khoảng ngày không hợp lệ, tối đa " + MAX_RANGE_DAYS + " ngày.");
        }
    }

    private static Instant max(Instant a, Instant b) { return a.isAfter(b) ? a : b; }

    private LocalDate today() { return VnTime.date(clock.instant()); }
}
