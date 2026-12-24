package vn.songtu.clinic.application.reception;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import vn.songtu.clinic.application.booking.Appointment;
import vn.songtu.clinic.application.booking.Appointment.CancelBy;
import vn.songtu.clinic.application.booking.Appointment.Source;
import vn.songtu.clinic.application.booking.BookingCodes;
import vn.songtu.clinic.application.booking.Idempotent;
import vn.songtu.clinic.application.booking.in.AppointmentView;
import vn.songtu.clinic.application.booking.out.AppointmentStore;
import vn.songtu.clinic.application.booking.out.IdempotencyStore;
import vn.songtu.clinic.application.catalog.in.CatalogViews.OfferedService;
import vn.songtu.clinic.application.catalog.in.CatalogViews.Room;
import vn.songtu.clinic.application.catalog.out.CatalogStore;
import vn.songtu.clinic.application.clinic.out.SettingsStore;
import vn.songtu.clinic.application.patient.Patient;
import vn.songtu.clinic.application.patient.PatientService;
import vn.songtu.clinic.application.patient.out.PatientStore;
import vn.songtu.clinic.application.reception.in.ReceptionUseCases;
import vn.songtu.clinic.application.reception.in.ReceptionViews.*;
import vn.songtu.clinic.application.reception.out.Debts;
import vn.songtu.clinic.application.reception.out.TicketStore;
import vn.songtu.clinic.application.schedule.Shift;
import vn.songtu.clinic.application.schedule.out.ShiftStore;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.application.shared.Secrets;
import vn.songtu.clinic.application.shared.out.AuditTrail;
import vn.songtu.clinic.application.shared.out.UnitOfWork;
import vn.songtu.clinic.application.visit.VisitListener;
import vn.songtu.clinic.domain.booking.AppointmentStatus;
import vn.songtu.clinic.domain.clinic.ClinicSettings;
import vn.songtu.clinic.domain.patient.AgeRules;
import vn.songtu.clinic.domain.patient.ConsentStatus;
import vn.songtu.clinic.domain.reception.PriorityReason;
import vn.songtu.clinic.domain.reception.QueueRules;
import vn.songtu.clinic.domain.reception.QueueRules.Place;
import vn.songtu.clinic.domain.reception.TicketStatus;
import vn.songtu.clinic.domain.schedule.ShiftStatus;
import vn.songtu.clinic.domain.schedule.Slots;
import vn.songtu.clinic.domain.schedule.Slots.Slot;
import vn.songtu.clinic.domain.shared.BusinessException;
import vn.songtu.clinic.domain.shared.Checks;
import vn.songtu.clinic.domain.shared.Ids;
import vn.songtu.clinic.domain.shared.Text;
import vn.songtu.clinic.domain.shared.VnTime;

/** Tiếp đón và hàng đợi. Khóa chéo hiếm khi xảy ra được giao dịch tự thử lại. */
public final class ReceptionService implements ReceptionUseCases {

    private static final Duration AFTER_SHIFT = Duration.ofMinutes(30);

    private final TicketStore tickets;
    private final AppointmentStore appointments;
    private final IdempotencyStore keys;
    private final PatientStore patients;
    private final PatientService patientService;
    private final CatalogStore catalog;
    private final ShiftStore shifts;
    private final SettingsStore settings;
    private final Debts debts;
    private final VisitListener visits;
    private final AuditTrail audit;
    private final UnitOfWork tx;
    private final Clock clock;

    public ReceptionService(TicketStore tickets, AppointmentStore appointments, IdempotencyStore keys, PatientStore patients, PatientService patientService,
                            CatalogStore catalog, ShiftStore shifts, SettingsStore settings, Debts debts, VisitListener visits, AuditTrail audit, UnitOfWork tx, Clock clock) {
        this.tickets = tickets;
        this.appointments = appointments;
        this.keys = keys;
        this.patients = patients;
        this.patientService = patientService;
        this.catalog = catalog;
        this.shifts = shifts;
        this.settings = settings;
        this.debts = debts;
        this.visits = visits;
        this.audit = audit;
        this.tx = tx;
        this.clock = clock;
    }

    // ---- Quầy

    @Override
    public List<DeskLookup> lookup(Actor actor, String qr, String text) {
        actor.must(Role.RECEPTIONIST);
        String token = Text.cleanOrNull(qr);
        String typed = Text.cleanOrNull(text);
        if (token == null && typed == null) throw BusinessException.invalid("INVALID", "Quét mã QR, hoặc nhập mã hẹn hay số điện thoại.");
        Instant from = VnTime.startOf(today());
        List<String> ids = tickets.findAppointments(token, typed == null ? null : typed.toUpperCase(), Text.phone(typed), from, from.plus(Duration.ofDays(60)));
        if (ids.isEmpty()) throw BusinessException.notFound("lịch hẹn");
        return ids.stream().map(id -> deskLookup(appointment(id))).toList();
    }

    private DeskLookup deskLookup(AppointmentView v) {
        BusinessException problem = problem(v);
        Patient p = patients.find(v.patientId()).orElseThrow();
        List<String> missing = new ArrayList<>();
        if (p.identityLast4() == null) missing.add("identityNo");
        if (p.address() == null) missing.add("address");
        if (AgeRules.needsWeight(p.dob(), today())) missing.add("childDetails");
        return new DeskLookup(v, problem == null ? null : problem.code(), problem == null ? null : problem.getMessage(), missing, debts.owedBy(v.patientId(), v.id()), position(v.id()));
    }

    /** Vì sao lịch này chưa tiếp đón được; null nếu được (UC-03). */
    private BusinessException problem(AppointmentView v) {
        ClinicSettings.Rules r = settings.load().rules();
        Instant now = clock.instant();
        if (v.status() == AppointmentStatus.PENDING) return BusinessException.conflict("NOT_CONFIRMED", "Lịch chưa được xác nhận. Duyệt lịch trước khi tiếp đón.");
        if (v.status() != AppointmentStatus.CONFIRMED) {
            return BusinessException.conflict("WRONG_STATUS", "Lịch đang ở trạng thái “" + v.status().label + "”" + (v.cancelReason() == null ? "." : ": " + v.cancelReason() + "."), Map.of("status", v.status().name()));
        }
        LocalDate day = VnTime.date(v.startAt());
        if (!day.equals(today())) return BusinessException.invalid("WRONG_DAY", "Lịch hẹn vào ngày " + VnTime.date(day) + ". Đổi sang hôm nay hoặc tiếp nhận như khách vãng lai.");
        Instant earliest = v.startAt().minus(Duration.ofMinutes(r.earlyCheckInMinutes()));
        if (now.isBefore(earliest)) return BusinessException.invalid("TOO_EARLY", "Tiếp đón được từ " + VnTime.time(earliest) + ".");
        Shift s = shifts.find(v.shiftId()).orElseThrow();
        if (s.status() != ShiftStatus.PUBLISHED) return BusinessException.conflict("SHIFT_RESOLVING", "Ca trực này đang được hủy. Chuyển khách sang bác sĩ khác.");
        if (!now.isBefore(s.endAt().plus(Duration.ofMinutes(s.delayMin())))) return BusinessException.conflict("SHIFT_ENDED", "Ca trực đã kết thúc.");
        return null;
    }

    @Override
    public QueueEntry checkIn(Actor actor, String appointmentId, CheckIn details) {
        actor.must(Role.RECEPTIONIST);
        CheckIn d = checked(details);
        return tx.call(() -> {
            Appointment a = appointments.lock(appointmentId).orElseThrow(() -> BusinessException.notFound("lịch hẹn"));
            if (a.status() == AppointmentStatus.CHECKED_IN || a.status() == AppointmentStatus.IN_PROGRESS) {
                return tickets.view(tickets.ofAppointment(a.id()).orElseThrow().id()).orElseThrow(); // hiện lại số đã cấp, không cấp số mới
            }
            BusinessException problem = problem(appointment(a.id()));
            if (problem != null) throw problem;
            Instant now = clock.instant();
            Patient p = patients.lock(a.patientId()).orElseThrow();
            complete(actor, p, d);
            if (!appointments.transition(a.id(), AppointmentStatus.CONFIRMED, AppointmentStatus.CHECKED_IN)) throw stale();
            Shift s = shifts.find(a.shiftId()).orElseThrow();
            Instant order = QueueRules.orderAt(a.startAt(), now, settings.load().rules().lateGraceMinutes(), s.delayMin());
            return enqueue(actor, a.id(), p, s, order, d, AppointmentStatus.CONFIRMED);
        });
    }

    @Override
    public QueueEntry walkIn(Actor actor, WalkIn c, String key) {
        actor.must(Role.RECEPTIONIST);
        new Checks().that(c.patientId() != null, "patientId", "Chọn người khám.").that(c.serviceId() != null, "serviceId", "Chọn dịch vụ.")
            .optional(c.reason(), "reason", "Lý do khám", 500).done();
        CheckIn d = checked(c.details());
        String appointmentId = tx.call(() -> Idempotent.run(keys, actor.userId(), key, c, clock.instant(), () -> admit(actor, c, d)));
        return tickets.view(tickets.ofAppointment(appointmentId).orElseThrow().id()).orElseThrow();
    }

    /** QT-10: lấy khung trống gần nhất trong ngày; hết khung thì chèn, có hạn mức theo ca. */
    private String admit(Actor actor, WalkIn c, CheckIn d) {
        Instant now = clock.instant();
        Patient p = patients.lock(c.patientId()).filter(x -> x.hiddenAt() == null).orElseThrow(() -> BusinessException.notFound("hồ sơ"));
        if (p.consentStatus() == ConsentStatus.WITHDRAWN) throw BusinessException.conflict("CONSENT_WITHDRAWN", "Hồ sơ này đã rút đồng ý xử lý dữ liệu.");
        complete(actor, p, d);
        Instant dayEnd = VnTime.startOf(today().plusDays(1));

        record Choice(Shift shift, OfferedService offer, List<Slot> run) { }
        List<Choice> open = new ArrayList<>();
        List<Choice> crowded = new ArrayList<>();
        for (Shift s : shifts.publishedOn(today())) {
            if (!now.isBefore(s.endAt()) || c.doctorId() != null && !c.doctorId().equals(s.doctorId())) continue;
            OfferedService offer = catalog.offer(s.doctorId(), c.serviceId()).orElse(null);
            if (offer == null) continue;
            // Khung đang chạy dở vẫn tính là còn trống.
            Slots.runs(appointments.takeable(s.doctorId(), now.minus(Duration.ofMinutes(s.slotMin())), dayEnd, null).stream().filter(x -> x.shiftId().equals(s.id())).toList(), offer.durationMin())
                .stream().filter(r -> r.getFirst().endAt().isAfter(now)).findFirst().ifPresent(r -> open.add(new Choice(s, offer, r)));
            if (tickets.overbooked(s.id()) < s.walkInLimit()) crowded.add(new Choice(s, offer, null));
        }
        Choice pick = open.stream().min(Comparator.comparing(x -> x.run().getFirst().startAt())).orElse(null);
        if (pick == null) {
            if (crowded.isEmpty()) throw BusinessException.conflict("SHIFT_FULL", "Hôm nay đã hết khung và hết hạn mức chèn. Đặt cho khách ngày khác.");
            if (!c.allowOverbook()) throw BusinessException.conflict("NO_SLOT", "Hôm nay đã hết khung trống. Vẫn chèn được vào cuối hàng.", Map.of("canOverbook", true));
            pick = crowded.stream().min(Comparator.comparing(x -> tickets.overbooked(x.shift().id()))).orElseThrow();
            shifts.lock(pick.shift().id()); // hai quầy cùng chèn không vượt được hạn mức
            if (tickets.overbooked(pick.shift().id()) >= pick.shift().walkInLimit()) throw BusinessException.conflict("SHIFT_FULL", "Ca này vừa hết hạn mức chèn.");
        }
        boolean overbook = pick.run() == null;
        Instant start = overbook ? now : pick.run().getFirst().startAt();
        Instant end = overbook ? now.plus(Duration.ofMinutes(pick.offer().durationMin())) : pick.run().getLast().endAt();
        appointments.upcoming(p.id(), now).stream().filter(a -> !a.status().isUpcoming() || a.startAt().isBefore(end) && a.endAt().isAfter(start)).findFirst().ifPresent(a -> {
            throw BusinessException.conflict("OVERLAP", "Khách đã có lịch " + a.code() + " (" + a.status().label + "). Tiếp đón lịch đó thay vì tạo mới.", Map.of("appointmentId", a.id()));
        });

        Appointment a = new Appointment(Ids.next(), BookingCodes.next(), Secrets.token(), p.id(), pick.shift().doctorId(), c.serviceId(), pick.shift().id(), start, end,
            AppointmentStatus.CHECKED_IN, Source.WALK_IN, pick.offer().price(), Text.cleanOrNull(c.reason()), null, 0, overbook, null, null, now, now);
        appointments.insert(a, actor.userId(), now);
        if (!overbook) {
            List<String> ids = pick.run().stream().map(Slot::id).sorted().toList();
            if (appointments.hold(ids, a.id()) != ids.size()) throw BusinessException.conflict("SLOT_TAKEN", "Khung vừa có người đặt. Bấm lại để lấy khung kế tiếp.");
        }
        Instant order = overbook ? QueueRules.last(waiting(pick.shift().doctorId()), now) : start;
        enqueue(actor, a.id(), p, pick.shift(), order, d, null);
        return a.id();
    }

    private QueueEntry enqueue(Actor actor, String appointmentId, Patient p, Shift s, Instant order, CheckIn d, AppointmentStatus from) {
        Instant now = clock.instant();
        requireFits(d.priority(), p);
        Ticket t = new Ticket(Ids.next(), appointmentId, s.roomId(), today(), tickets.nextNumber(s.roomId(), today()), TicketStatus.WAITING, d.priority(), order, 0, null,
            d.weightKg(), Text.cleanOrNull(d.companionName()));
        tickets.insert(t, now);
        appointments.log(appointmentId, "CHECK_IN", from, AppointmentStatus.CHECKED_IN, actor.userId(), null, now);
        if (d.priority() != null) audit.record(actor, "PRIORITY_SET", "ticket", t.id(), Map.of("reason", d.priority()));
        visits.checkedIn(appointmentId);
        return tickets.view(t.id()).orElseThrow();
    }

    @Override
    public List<RoomQueue> queues(Actor actor) {
        actor.must(Role.RECEPTIONIST, Role.ADMIN);
        List<QueueEntry> all = tickets.ofDay(today(), null);
        List<ShiftInfo> working = tickets.shiftsOf(today());
        List<RoomQueue> out = new ArrayList<>();
        for (Room r : catalog.rooms()) {
            List<QueueEntry> mine = all.stream().filter(e -> e.label().startsWith(r.code() + "-")).toList();
            List<ShiftInfo> here = working.stream().filter(s -> s.roomId().equals(r.id())).toList();
            if (!mine.isEmpty() || !here.isEmpty()) out.add(new RoomQueue(r.id(), r.code(), r.name(), here, sorted(mine)));
        }
        return out;
    }

    @Override
    public QueueEntry prioritise(Actor actor, String ticketId, PriorityReason reason) {
        actor.must(Role.RECEPTIONIST);
        return tx.call(() -> {
            Ticket t = lock(ticketId);
            if (t.status() != TicketStatus.WAITING && t.status() != TicketStatus.SKIPPED) throw stale();
            if (reason != null) requireFits(reason, patients.find(appointments.find(t.appointmentId()).orElseThrow().patientId()).orElseThrow());
            tickets.setPriority(ticketId, reason);
            audit.record(actor, reason == null ? "PRIORITY_REMOVED" : "PRIORITY_SET", "ticket", ticketId, reason == null ? Map.of() : Map.of("reason", reason));
            return view(ticketId);
        });
    }

    @Override
    public QueueEntry comeBack(Actor actor, String ticketId) {
        actor.must(Role.RECEPTIONIST);
        return tx.call(() -> backInLine(lock(ticketId), TicketStatus.SKIPPED));
    }

    /** QT-26: giữ giá và mốc thứ tự, cấp số mới ở phòng mới. */
    @Override
    public QueueEntry transfer(Actor actor, String ticketId, String shiftId) {
        actor.must(Role.RECEPTIONIST, Role.ADMIN);
        return tx.call(() -> {
            Ticket peek = tickets.lock(ticketId).orElseThrow(() -> BusinessException.notFound("phiếu"));
            Appointment a = appointments.lock(peek.appointmentId()).orElseThrow();
            if (a.status() != AppointmentStatus.CHECKED_IN || peek.status() == TicketStatus.IN_ROOM) throw stale();
            Shift to = shifts.lock(shiftId).filter(s -> s.status() == ShiftStatus.PUBLISHED && s.workDate().equals(today()) && clock.instant().isBefore(s.endAt()))
                .orElseThrow(() -> BusinessException.conflict("SHIFT_STATUS", "Ca trực này không nhận khách lúc này."));
            if (to.id().equals(a.shiftId())) throw BusinessException.invalid("SAME_SHIFT", "Khách đang ở đúng ca này.");
            catalog.offer(to.doctorId(), a.serviceId()).orElseThrow(() -> BusinessException.invalid("NOT_OFFERED", "Bác sĩ này không thực hiện dịch vụ khách đã đặt."));
            Instant now = clock.instant();
            appointments.release(a.id(), List.of(), now);
            appointments.moveVisit(a.id(), to.doctorId(), to.id());
            tickets.moveTo(ticketId, to.roomId(), tickets.nextNumber(to.roomId(), today()), peek.orderAt());
            appointments.log(a.id(), "TRANSFER", a.status(), a.status(), actor.userId(), null, now);
            audit.record(actor, "PATIENT_TRANSFERRED", "ticket", ticketId, Map.of("from", a.doctorId(), "to", to.doctorId()));
            return view(ticketId);
        });
    }

    @Override
    public void leave(Actor actor, String ticketId, String reason) {
        actor.must(Role.RECEPTIONIST);
        new Checks().text(reason, "reason", "Lý do", 300).done();
        tx.run(() -> abandon(actor, lock(ticketId), CancelBy.PATIENT, Text.clean(reason)));
    }

    private void abandon(Actor actor, Ticket t, CancelBy by, String reason) {
        Instant now = clock.instant();
        if (!appointments.cancel(t.appointmentId(), AppointmentStatus.CHECKED_IN, by, reason, now)) throw stale();
        tickets.transition(t.id(), t.status(), TicketStatus.CANCELLED);
        appointments.release(t.appointmentId(), List.of(), now);
        appointments.log(t.appointmentId(), "LEAVE", AppointmentStatus.CHECKED_IN, AppointmentStatus.CANCELLED, actor.userId(), reason, now);
        visits.abandoned(t.appointmentId());
    }

    // ---- Phòng khám

    @Override
    public List<QueueEntry> myQueue(Actor actor) { return sorted(tickets.ofDay(today(), doctorOf(actor))); }

    @Override
    public QueueEntry callNext(Actor actor) {
        String doctorId = doctorOf(actor);
        return tx.call(() -> {
            shifts.lockDoctorAndRoom(doctorId, ""); // hai màn hình cùng bấm phải lần lượt, nếu không mỗi bên gọi một khách
            List<QueueEntry> all = tickets.ofDay(today(), doctorId);
            requireRoomFree(all, null);
            if (all.stream().anyMatch(e -> e.status() == TicketStatus.CALLED)) throw BusinessException.conflict("HAS_CALLED", "Đang gọi một khách. Xác nhận khách vào hoặc bỏ qua trước.");
            for (QueueEntry e : sorted(all)) {
                if (e.status() == TicketStatus.WAITING && tickets.transition(e.id(), TicketStatus.WAITING, TicketStatus.CALLED)) {
                    tickets.called(e.id(), clock.instant());
                    return view(e.id());
                }
            }
            throw BusinessException.conflict("QUEUE_EMPTY", "Không còn ai đang chờ.");
        });
    }

    @Override
    public QueueEntry callAgain(Actor actor, String ticketId) {
        return tx.call(() -> {
            Ticket t = own(actor, ticketId, TicketStatus.CALLED);
            if (t.callCount() >= maxCalls()) throw BusinessException.conflict("CALL_LIMIT", "Đã gọi " + maxCalls() + " lần. Bỏ qua khách này để gọi người kế tiếp.");
            tickets.called(ticketId, clock.instant());
            return view(ticketId);
        });
    }

    @Override
    public QueueEntry skip(Actor actor, String ticketId) {
        return tx.call(() -> {
            Ticket t = own(actor, ticketId, TicketStatus.CALLED);
            if (t.callCount() < maxCalls()) throw BusinessException.conflict("CALL_MORE", "Mới gọi " + t.callCount() + " lần. Gọi đủ " + maxCalls() + " lần rồi hãy bỏ qua.");
            tickets.transition(ticketId, TicketStatus.CALLED, TicketStatus.SKIPPED);
            return view(ticketId);
        });
    }

    @Override
    public QueueEntry start(Actor actor, String ticketId) {
        String doctorId = doctorOf(actor);
        return tx.call(() -> {
            shifts.lockDoctorAndRoom(doctorId, "");
            Ticket t = own(actor, ticketId, TicketStatus.CALLED);
            requireRoomFree(tickets.ofDay(today(), doctorId), ticketId);
            tickets.transition(ticketId, TicketStatus.CALLED, TicketStatus.IN_ROOM);
            // Khách quay lại sau xét nghiệm thì lịch đã ở Đang khám.
            if (appointments.transition(t.appointmentId(), AppointmentStatus.CHECKED_IN, AppointmentStatus.IN_PROGRESS)) {
                appointments.log(t.appointmentId(), "START", AppointmentStatus.CHECKED_IN, AppointmentStatus.IN_PROGRESS, actor.userId(), null, clock.instant());
                visits.started(t.appointmentId());
            }
            return view(ticketId);
        });
    }

    @Override
    public QueueEntry awaitResult(Actor actor, String ticketId) {
        return tx.call(() -> {
            own(actor, ticketId, TicketStatus.IN_ROOM);
            tickets.transition(ticketId, TicketStatus.IN_ROOM, TicketStatus.WAITING_RESULT);
            return view(ticketId);
        });
    }

    @Override
    public QueueEntry resultReady(Actor actor, String ticketId) {
        return tx.call(() -> backInLine(actor.role() == Role.RECEPTIONIST ? lock(ticketId) : own(actor, ticketId, TicketStatus.WAITING_RESULT), TicketStatus.WAITING_RESULT));
    }

    private QueueEntry backInLine(Ticket t, TicketStatus from) {
        String doctorId = appointments.find(t.appointmentId()).orElseThrow().doctorId();
        Instant order = QueueRules.afterNext(waiting(doctorId), clock.instant());
        if (!tickets.transition(t.id(), from, TicketStatus.WAITING)) throw stale();
        tickets.setOrder(t.id(), order);
        return view(t.id());
    }

    // ---- Công khai và tác vụ nền

    @Override
    public List<BoardRoom> board() {
        List<QueueEntry> all = sorted(tickets.ofDay(today(), null));
        List<ShiftInfo> working = tickets.shiftsOf(today());
        return catalog.rooms().stream().filter(r -> working.stream().anyMatch(s -> s.roomId().equals(r.id()))).map(r -> {
            List<QueueEntry> here = all.stream().filter(e -> e.label().startsWith(r.code() + "-")).toList();
            String current = here.stream().filter(e -> e.status() == TicketStatus.CALLED).findFirst()
                .or(() -> here.stream().filter(e -> e.status() == TicketStatus.IN_ROOM).findFirst()).map(QueueEntry::label).orElse(null);
            return new BoardRoom(r.code(), r.name(), current, here.stream().filter(e -> e.status() == TicketStatus.WAITING).limit(3).map(QueueEntry::label).toList());
        }).toList();
    }

    /** Vị trí hiện trên thẻ hẹn; null nếu chưa tiếp đón. */
    public Position position(String appointmentId) {
        return tickets.ofAppointment(appointmentId).map(t -> {
            QueueEntry mine = view(t.id());
            List<QueueEntry> line = sorted(tickets.ofDay(t.workDate(), mine.doctorId())).stream().filter(e -> e.status() == TicketStatus.WAITING).toList();
            int ahead = mine.status() == TicketStatus.WAITING ? (int) line.stream().takeWhile(e -> !e.id().equals(mine.id())).count() : 0;
            return new Position(mine.label(), mine.status(), ahead, shifts.find(mine.shiftId()).orElseThrow().delayMin());
        }).orElse(null);
    }

    @Override
    public int closeAbandoned() {
        List<String> skipped = tickets.skippedAfterShift(clock.instant().minus(AFTER_SHIFT));
        skipped.forEach(id -> tx.run(() -> close(id, CancelBy.PATIENT, "Khách bỏ về")));
        List<String> old = tickets.leftFromBefore(today());
        old.forEach(id -> tx.run(() -> {
            Ticket t = lock(id);
            if (close(id, CancelBy.CLINIC, "Phòng khám không kịp khám trong ngày")) appointments.addCall(t.appointmentId(), "NOT_SEEN", clock.instant());
        }));
        return skipped.size() + old.size();
    }

    private boolean close(String ticketId, CancelBy by, String reason) {
        Ticket t = lock(ticketId);
        if (appointments.lock(t.appointmentId()).orElseThrow().status() != AppointmentStatus.CHECKED_IN) return false;
        abandon(Actor.SYSTEM, t, by, reason);
        return true;
    }

    // ---- Dùng chung

    /** Bổ sung thông tin còn trống tại quầy: số định danh, địa chỉ, cân nặng và người đưa trẻ đi khám. */
    private void complete(Actor actor, Patient p, CheckIn d) { patientService.fillBlanks(actor, p, d.identityNo(), d.address()); }

    private static CheckIn checked(CheckIn d) {
        CheckIn x = d == null ? new CheckIn(null, null, null, null, null) : d;
        new Checks().that(x.weightKg() == null || x.weightKg() > 0.5 && x.weightKg() < 300, "weightKg", "Cân nặng không hợp lệ.")
            .optional(x.companionName(), "companionName", "Người đưa khám", 100).done();
        return x;
    }

    private void requireFits(PriorityReason reason, Patient p) {
        if (reason != null && !reason.fits(p.dob(), today())) throw BusinessException.invalid("PRIORITY_MISMATCH", "Lý do ưu tiên không khớp với tuổi của người bệnh.");
    }

    private void requireRoomFree(List<QueueEntry> all, String except) {
        all.stream().filter(e -> e.status() == TicketStatus.IN_ROOM && !e.id().equals(except)).findFirst().ifPresent(e -> {
            throw BusinessException.conflict("HAS_OPEN_EXAM", "Đang khám " + e.label() + ". Hoàn tất hoặc chuyển sang chờ kết quả trước.", Map.of("ticketId", e.id()));
        });
    }

    private List<Place> waiting(String doctorId) {
        return tickets.ofDay(today(), doctorId).stream().filter(e -> e.status() == TicketStatus.WAITING).map(ReceptionService::place).toList();
    }

    private static List<QueueEntry> sorted(List<QueueEntry> all) { return all.stream().sorted(Comparator.comparing(ReceptionService::place, QueueRules.ORDER)).toList(); }

    private static Place place(QueueEntry e) { return new Place(e.priorityReason() != null, e.orderAt(), e.number()); }

    private Ticket lock(String id) { return tickets.lock(id).orElseThrow(() -> BusinessException.notFound("phiếu")); }

    private Ticket own(Actor actor, String ticketId, TicketStatus expected) {
        String doctorId = doctorOf(actor);
        Ticket t = lock(ticketId);
        if (!appointments.find(t.appointmentId()).orElseThrow().doctorId().equals(doctorId)) throw BusinessException.notFound("phiếu");
        if (t.status() != expected) throw stale();
        return t;
    }

    private String doctorOf(Actor actor) { return catalog.doctorIdOf(actor.must(Role.DOCTOR).userId()).orElseThrow(() -> BusinessException.notFound("bác sĩ")); }

    private QueueEntry view(String id) { return tickets.view(id).orElseThrow(); }

    private AppointmentView appointment(String id) { return appointments.view(id).orElseThrow(() -> BusinessException.notFound("lịch hẹn")); }

    private int maxCalls() { return settings.load().rules().maxCalls(); }

    private LocalDate today() { return VnTime.date(clock.instant()); }

    private static BusinessException stale() { return BusinessException.conflict("WRONG_STATUS", "Trạng thái vừa thay đổi. Danh sách đã được tải lại."); }
}
