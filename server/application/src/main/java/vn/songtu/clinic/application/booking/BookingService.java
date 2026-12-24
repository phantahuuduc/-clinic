package vn.songtu.clinic.application.booking;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import vn.songtu.clinic.application.booking.Appointment.CancelBy;
import vn.songtu.clinic.application.booking.Appointment.Source;
import vn.songtu.clinic.application.booking.in.AppointmentView;
import vn.songtu.clinic.application.booking.in.BookingJobs;
import vn.songtu.clinic.application.booking.in.BookingUseCases;
import vn.songtu.clinic.application.booking.out.AppointmentStore;
import vn.songtu.clinic.application.booking.out.FollowUpLinks;
import vn.songtu.clinic.application.booking.out.IdempotencyStore;
import vn.songtu.clinic.application.catalog.in.CatalogUseCases.DoctorFilter;
import vn.songtu.clinic.application.catalog.in.CatalogViews.DoctorCard;
import vn.songtu.clinic.application.catalog.in.CatalogViews.OfferedService;
import vn.songtu.clinic.application.catalog.out.CatalogStore;
import vn.songtu.clinic.application.clinic.out.SettingsStore;
import vn.songtu.clinic.application.patient.Patient;
import vn.songtu.clinic.application.patient.out.PatientStore;
import vn.songtu.clinic.application.reception.in.ReceptionViews.Position;
import vn.songtu.clinic.application.schedule.Shift;
import vn.songtu.clinic.application.schedule.in.ScheduleUseCases.Availability;
import vn.songtu.clinic.application.schedule.out.ShiftStore;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Page;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.application.shared.Secrets;
import vn.songtu.clinic.application.shared.out.AuditTrail;
import vn.songtu.clinic.application.shared.out.RateLimiter;
import vn.songtu.clinic.application.shared.out.UnitOfWork;
import vn.songtu.clinic.domain.booking.AppointmentStatus;
import vn.songtu.clinic.domain.booking.BookingRules;
import vn.songtu.clinic.domain.clinic.ClinicSettings;
import vn.songtu.clinic.domain.patient.ConsentStatus;
import vn.songtu.clinic.domain.schedule.ShiftStatus;
import vn.songtu.clinic.domain.schedule.Slots;
import vn.songtu.clinic.domain.schedule.Slots.Slot;
import vn.songtu.clinic.domain.shared.BusinessException;
import vn.songtu.clinic.domain.shared.Checks;
import vn.songtu.clinic.domain.shared.Ids;
import vn.songtu.clinic.domain.shared.Text;
import vn.songtu.clinic.domain.shared.VnTime;

/** Đặt, đổi, hủy lịch (SDS 3.1, 3.2). Thứ tự khóa luôn là: hồ sơ, lịch hẹn, khung giờ. */
public final class BookingService implements BookingUseCases, BookingJobs {

    private static final Duration NO_SHOW_WINDOW = Duration.ofDays(90);
    private static final Duration AFTER_SHIFT = Duration.ofMinutes(30);
    private static final Duration REMIND_BEFORE = Duration.ofHours(24);
    private static final int BATCH = 200;

    private final AppointmentStore store;
    private final IdempotencyStore keys;
    private final PatientStore patients;
    private final CatalogStore catalog;
    private final ShiftStore shifts;
    private final SettingsStore settings;
    private final BookingMails mails;
    private final OpenTimes openTimes;
    private final Function<String, Position> positions;
    private final FollowUpLinks followUps;
    private final RateLimiter limiter;
    private final AuditTrail audit;
    private final UnitOfWork tx;
    private final Clock clock;

    public BookingService(AppointmentStore store, IdempotencyStore keys, PatientStore patients, CatalogStore catalog, ShiftStore shifts, SettingsStore settings,
                          OpenTimes openTimes, BookingMails mails, Function<String, Position> positions, FollowUpLinks followUps, RateLimiter limiter, AuditTrail audit, UnitOfWork tx, Clock clock) {
        this.store = store;
        this.keys = keys;
        this.patients = patients;
        this.catalog = catalog;
        this.shifts = shifts;
        this.settings = settings;
        this.mails = mails;
        this.openTimes = openTimes;
        this.positions = positions;
        this.followUps = followUps;
        this.limiter = limiter;
        this.audit = audit;
        this.tx = tx;
        this.clock = clock;
    }

    /** Giờ còn trống, do phần ca trực cung cấp. */
    @FunctionalInterface
    public interface OpenTimes {
        List<Availability> find(String serviceId, String doctorId, LocalDate from, LocalDate to, boolean desk);
    }

    // ---- Bệnh nhân

    @Override
    public Ticket book(Actor actor, Book command, String key) {
        actor.must(Role.PATIENT);
        check(command);
        limiter.take("book:" + actor.userId(), 10, Duration.ofHours(1));
        return ticket(tx.call(() -> Idempotent.run(keys, actor.userId(), key, command, clock.instant(), () -> place(actor, command, Source.ONLINE))));
    }

    @Override
    public List<Ticket> mine(Actor actor) {
        return store.ofOwner(actor.must(Role.PATIENT).userId(), BATCH).stream().map(this::ticket).toList();
    }

    @Override
    public Ticket ticket(Actor actor, String id) {
        requireOwn(actor, id);
        return ticket(id);
    }

    @Override
    public Ticket rescheduleMine(Actor actor, String id, Reschedule command) {
        requireOwn(actor, id);
        ClinicSettings.Rules rules = settings.load().rules();
        tx.run(() -> {
            Appointment a = lockWithPatient(id);
            if (!a.status().isUpcoming()) throw stale(a.status());
            requireInTime(a, rules);
            if (a.rescheduleCount() >= rules.maxReschedules()) {
                throw BusinessException.conflict("RESCHEDULE_LIMIT", "Lịch này đã đổi " + rules.maxReschedules() + " lần. Gọi " + hotline() + " để được hỗ trợ.");
            }
            requireWindow(command.startAt(), rules);
            move(actor, a, command, true);
        });
        return ticket(id);
    }

    @Override
    public Ticket cancelMine(Actor actor, String id, String reason) {
        requireOwn(actor, id);
        new Checks().text(reason, "reason", "Lý do hủy", 300).done();
        tx.run(() -> {
            Appointment a = lock(id);
            if (!a.status().isUpcoming()) throw stale(a.status());
            if (a.status() == AppointmentStatus.CONFIRMED) requireInTime(a, settings.load().rules());
            cancel(actor, a, CancelBy.PATIENT, Text.clean(reason), "Bạn đã hủy lịch hẹn này.", false);
        });
        return ticket(id);
    }

    // ---- Lễ tân

    @Override
    public AppointmentView bookByPhone(Actor actor, Book command, String key) {
        actor.must(Role.RECEPTIONIST);
        check(command);
        return view(tx.call(() -> Idempotent.run(keys, actor.userId(), key, command, clock.instant(), () -> place(actor, command, Source.HOTLINE))));
    }

    @Override
    public AppointmentView confirm(Actor actor, String id) {
        actor.must(Role.RECEPTIONIST);
        tx.run(() -> {
            Appointment a = lock(id);
            if (a.status() != AppointmentStatus.PENDING) throw stale(a.status());
            if (a.confirmDeadline().isBefore(clock.instant())) throw BusinessException.conflict("CONFIRM_EXPIRED", "Đã quá hạn xác nhận lịch này.");
            if (shifts.find(a.shiftId()).orElseThrow().status() != ShiftStatus.PUBLISHED) {
                throw BusinessException.conflict("SHIFT_RESOLVING", "Ca trực đang được xử lý hủy. Chuyển hoặc hủy lịch này thay vì xác nhận.");
            }
            transition(actor, a, AppointmentStatus.CONFIRMED, "CONFIRM", null);
            mails.confirmed(view(id));
        });
        return view(id);
    }

    @Override
    public AppointmentView reject(Actor actor, String id, String reason) {
        actor.must(Role.RECEPTIONIST);
        new Checks().text(reason, "reason", "Lý do từ chối", 300).done();
        tx.run(() -> {
            Appointment a = lock(id);
            if (a.status() != AppointmentStatus.PENDING) throw stale(a.status());
            cancel(actor, a, CancelBy.CLINIC, Text.clean(reason), "Rất tiếc, phòng khám không nhận được lịch này. Lý do: " + Text.clean(reason), true);
        });
        return view(id);
    }

    @Override
    public AppointmentView reschedule(Actor actor, String id, Reschedule command) {
        actor.must(Role.RECEPTIONIST, Role.ADMIN);
        tx.run(() -> {
            Appointment a = lockWithPatient(id);
            if (!a.status().isUpcoming()) throw stale(a.status());
            move(actor, a, command, false);
        });
        return view(id);
    }

    /** Giá do máy chủ tính ở cả hai bước xem và đổi, nên màn hình không bao giờ gửi sai giá (QT-07, QT-27). */
    @Override
    public List<Availability> openings(Actor actor, String id, LocalDate from, LocalDate to) {
        boolean desk = actor.must(Role.PATIENT, Role.RECEPTIONIST, Role.ADMIN).role() != Role.PATIENT;
        if (!desk) requireOwn(actor, id);
        Appointment a = store.find(id).orElseThrow(() -> BusinessException.notFound("lịch hẹn"));
        boolean clinicFault = clinicFault(a);
        List<Availability> open = openTimes.find(a.serviceId(), null, from, to, desk);
        if (open.isEmpty()) open = openTimes.find(a.serviceId(), a.doctorId(), from, to, desk);
        return open.stream().map(o -> keepsPrice(a, o.doctorId(), clinicFault) ? new Availability(o.doctorId(), o.doctorName(), o.date(), a.price(), o.starts()) : o).toList();
    }

    @Override
    public AppointmentView cancel(Actor actor, String id, String reason, boolean byPatient) {
        actor.must(Role.RECEPTIONIST, Role.ADMIN);
        new Checks().text(reason, "reason", "Lý do hủy", 300).done();
        tx.run(() -> {
            Appointment a = lock(id);
            if (!a.status().isUpcoming()) throw stale(a.status());
            String clean = Text.clean(reason);
            cancel(actor, a, byPatient ? CancelBy.PATIENT : CancelBy.CLINIC, clean,
                byPatient ? "Lịch hẹn đã được hủy theo yêu cầu của bạn." : "Phòng khám phải hủy lịch hẹn này. Lý do: " + clean + ". Chúng tôi xin lỗi vì sự bất tiện.", !byPatient);
        });
        return view(id);
    }

    @Override
    public Page<AppointmentView> search(Actor actor, LocalDate from, LocalDate to, AppointmentStatus status, String q, int page, int size) {
        actor.must(Role.RECEPTIONIST, Role.ADMIN);
        return store.search(from, to, status, Text.clean(q), Math.max(0, page), Page.clampSize(size));
    }

    @Override
    public List<AppointmentView> affected(Actor actor, String shiftId) {
        actor.must(Role.RECEPTIONIST, Role.ADMIN);
        Shift s = shifts.find(shiftId).orElseThrow(() -> BusinessException.notFound("ca trực"));
        return s.cutFrom() == null ? List.of() : store.activeInShift(shiftId, s.cutFrom());
    }

    @Override
    public List<CallTask> calls(Actor actor) {
        actor.must(Role.RECEPTIONIST, Role.ADMIN);
        return store.openCalls(clock.instant().minus(Duration.ofDays(7))).stream()
            .map(c -> new CallTask(c.id(), c.reason(), c.result(), c.note(), c.createdAt(), view(c.appointmentId()))).toList();
    }

    @Override
    public void finishCall(Actor actor, String callId, CallResult result, String note) {
        actor.must(Role.RECEPTIONIST);
        new Checks().that(result != null, "result", "Chọn kết quả cuộc gọi.").optional(note, "note", "Ghi chú", 200).done();
        tx.run(() -> {
            AppointmentStore.Call c = store.call(callId).orElseThrow(() -> BusinessException.notFound("cuộc gọi"));
            if (c.result() != null && !CallResult.NO_ANSWER.name().equals(c.result())) {
                throw BusinessException.conflict("CALL_DONE", "Người khác vừa gọi khách này xong. Danh sách đã được tải lại.");
            }
            store.finishCall(callId, result.name(), Text.cleanOrNull(note), actor.userId(), clock.instant());
            Appointment a = lock(c.appointmentId());
            if (result == CallResult.CANCELLED && a.status().isUpcoming()) {
                cancel(actor, a, CancelBy.PATIENT, "Khách báo hủy qua điện thoại", "Lịch hẹn đã được hủy theo yêu cầu của bạn.", false);
            }
        });
    }

    // ---- Tác vụ nền

    @Override
    public int expireUnconfirmed() {
        List<Appointment> due = store.pendingPast(clock.instant(), BATCH);
        for (Appointment stale : due) {
            tx.run(() -> {
                Appointment a = lock(stale.id());
                if (a.status() != AppointmentStatus.PENDING || !a.confirmDeadline().isBefore(clock.instant())) return;
                cancel(Actor.SYSTEM, a, CancelBy.SYSTEM, "Quá hạn xác nhận", "Phòng khám chưa kịp xác nhận nên lịch đã tự hủy. Bạn có thể chọn giờ khác hoặc gọi " + hotline() + ".", true);
            });
        }
        return due.size();
    }

    @Override
    public int markNoShows() {
        List<Appointment> due = store.missed(clock.instant().minus(AFTER_SHIFT), BATCH);
        for (Appointment a : due) {
            tx.run(() -> {
                if (store.transition(a.id(), AppointmentStatus.CONFIRMED, AppointmentStatus.NO_SHOW)) {
                    store.log(a.id(), "NO_SHOW", AppointmentStatus.CONFIRMED, AppointmentStatus.NO_SHOW, null, null, clock.instant());
                    followUps.release(a.id());
                }
            });
        }
        return due.size();
    }

    @Override
    public int remind() {
        List<Appointment> due = store.toRemind(clock.instant(), clock.instant().plus(REMIND_BEFORE), BATCH);
        due.forEach(a -> tx.run(() -> mails.remind(view(a.id()))));
        return due.size();
    }

    @Override
    public int forgetOldKeys() { return keys.deleteBefore(clock.instant().minus(Duration.ofHours(24))); }

    // ---- Dùng chung

    private String place(Actor actor, Book c, Source source) {
        ClinicSettings s = settings.load();
        Instant now = clock.instant();
        Patient p = patients.lock(c.patientId()).filter(x -> x.hiddenAt() == null && (source != Source.ONLINE || actor.userId().equals(x.ownerUserId())))
            .orElseThrow(() -> BusinessException.notFound("hồ sơ"));
        if (p.consentStatus() == ConsentStatus.WITHDRAWN) {
            throw BusinessException.conflict("CONSENT_WITHDRAWN", "Hồ sơ này đã rút đồng ý xử lý dữ liệu. Đồng ý lại rồi đặt lịch.");
        }
        if (source == Source.ONLINE) requireWindow(c.startAt(), s.rules());
        else if (!c.startAt().isAfter(now)) throw BusinessException.invalid("TOO_LATE", "Giờ này đã qua.");
        String doctorId = c.doctorId() != null ? c.doctorId() : leastBusy(c.serviceId(), c.startAt());
        OfferedService offer = offer(doctorId, c.serviceId());
        requirePrice(c.expectedPrice(), offer.price());
        List<Slot> run = run(doctorId, c.startAt(), offer.durationMin(), null, c.serviceId());
        Instant end = run.getLast().endAt();
        requireFree(p.id(), c.startAt(), end, null, s.rules().maxUpcoming());

        boolean needsApproval = source == Source.ONLINE && (!s.rules().autoConfirm() || store.noShows(p.id(), now.minus(NO_SHOW_WINDOW)) >= s.rules().noShowLimit());
        AppointmentStatus status = needsApproval ? AppointmentStatus.PENDING : AppointmentStatus.CONFIRMED;
        Instant deadline = needsApproval ? BookingRules.confirmDeadline(now, c.startAt(), s, d -> shifts.holiday(d).isPresent()) : null;
        Appointment a = new Appointment(Ids.next(), BookingCodes.next(), Secrets.token(), p.id(), doctorId, c.serviceId(), run.getFirst().shiftId(), c.startAt(), end, status, source,
            offer.price(), Text.cleanOrNull(c.reason()), deadline, 0, false, null, null, null, now);
        store.insert(a, actor.userId(), now);
        hold(run, a.id(), doctorId, c.serviceId());
        if (c.followUpId() != null && !followUps.use(c.followUpId(), p.id(), a.id())) {
            throw BusinessException.conflict("FOLLOW_UP_USED", "Đề nghị tái khám này đã được đặt hoặc đã hết hạn.");
        }
        store.log(a.id(), "BOOK", null, status, actor.userId(), source.name(), now);
        mails.placed(view(a.id()));
        return a.id();
    }

    /** Khung mới phải chiếm được rồi khung cũ mới được trả; lỗi ở đâu thì hoàn tác cả giao dịch (QT-07). */
    private void move(Actor actor, Appointment a, Reschedule c, boolean self) {
        Instant now = clock.instant();
        new Checks().that(c.startAt() != null, "startAt", "Chọn giờ mới.").done();
        if (!c.startAt().isAfter(now)) throw BusinessException.invalid("TOO_LATE", "Giờ này đã qua.");
        String doctorId = c.doctorId() == null ? a.doctorId() : c.doctorId();
        if (doctorId.equals(a.doctorId()) && c.startAt().equals(a.startAt())) throw BusinessException.invalid("SAME_TIME", "Giờ mới trùng giờ cũ.");
        boolean clinicFault = clinicFault(a);
        boolean sameDoctor = doctorId.equals(a.doctorId());
        // Dịch vụ vừa ngừng nhận khách mới thì lịch đã đặt vẫn đổi giờ được với chính bác sĩ đó (QT-30).
        OfferedService offer = catalog.offer(doctorId, a.serviceId()).or(() -> sameDoctor ? catalog.service(a.serviceId())
            .map(s -> new OfferedService(s.id(), s.name(), a.price(), s.durationMin())) : Optional.empty())
            .orElseThrow(() -> BusinessException.invalid("NOT_OFFERED", "Bác sĩ không thực hiện dịch vụ này."));
        long price = keepsPrice(a, doctorId, clinicFault) ? a.price() : offer.price();
        requirePrice(c.expectedPrice(), price);
        List<Slot> run = run(doctorId, c.startAt(), offer.durationMin(), a.id(), a.serviceId());
        Instant end = run.getLast().endAt();
        requireFree(a.patientId(), c.startAt(), end, a.id(), Integer.MAX_VALUE);

        List<String> keep = run.stream().map(Slot::id).toList();
        List<Slot> fresh = store.takeable(doctorId, c.startAt(), end, null).stream().filter(s -> keep.contains(s.id())).toList();
        hold(fresh, a.id(), doctorId, a.serviceId());
        store.release(a.id(), keep, now);
        Instant deadline = a.confirmDeadline() == null ? null
            : BookingRules.confirmDeadline(now, c.startAt(), settings.load(), d -> shifts.holiday(d).isPresent());
        store.move(a.id(), doctorId, run.getFirst().shiftId(), c.startAt(), end, price, self, deadline, now);
        store.log(a.id(), "MOVE", a.status(), a.status(), actor.userId(), VnTime.full(a.startAt()) + " → " + VnTime.full(c.startAt()), now);
        mails.moved(view(a.id()), clinicFault);
    }

    private boolean clinicFault(Appointment a) { return shifts.find(a.shiftId()).orElseThrow().status() == ShiftStatus.RESOLVING; }

    /** Cùng bác sĩ, hoặc phòng khám hủy ca, thì khách trả đúng giá đã chốt lúc đặt. */
    private static boolean keepsPrice(Appointment a, String doctorId, boolean clinicFault) { return clinicFault || doctorId.equals(a.doctorId()); }

    private void cancel(Actor actor, Appointment a, CancelBy by, String reason, String mailLead, boolean mustReach) {
        Instant now = clock.instant();
        if (!store.cancel(a.id(), a.status(), by, reason, now)) throw stale(a.status());
        store.release(a.id(), List.of(), now);
        followUps.release(a.id());
        store.log(a.id(), "CANCEL", a.status(), AppointmentStatus.CANCELLED, actor.userId(), reason, now);
        if (by == CancelBy.CLINIC) audit.record(actor, "APPOINTMENT_CANCELLED", "appointment", a.id(), Map.of("reason", reason));
        mails.cancelled(view(a.id()), mailLead, mustReach);
    }

    private void transition(Actor actor, Appointment a, AppointmentStatus to, String action, String note) {
        if (!a.status().canBecome(to) || !store.transition(a.id(), a.status(), to)) throw stale(a.status());
        store.log(a.id(), action, a.status(), to, actor.userId(), note, clock.instant());
    }

    private void hold(List<Slot> slots, String appointmentId, String doctorId, String serviceId) {
        List<String> ids = slots.stream().map(Slot::id).sorted().toList(); // cùng thứ tự để tránh khóa chéo
        if (!ids.isEmpty() && store.hold(ids, appointmentId) != ids.size()) throw slotTaken(doctorId, serviceId, slots.getFirst().startAt());
    }

    private List<Slot> run(String doctorId, Instant start, int minutes, String own, String serviceId) {
        return Slots.runs(store.takeable(doctorId, start, start.plus(Duration.ofHours(6)), own), minutes).stream()
            .filter(r -> r.getFirst().startAt().equals(start)).findFirst().orElseThrow(() -> slotTaken(doctorId, serviceId, start));
    }

    private BusinessException slotTaken(String doctorId, String serviceId, Instant wanted) {
        int minutes = catalog.offer(doctorId, serviceId).map(OfferedService::durationMin).orElse(30);
        List<String> nearest = Slots.runs(store.takeable(doctorId, clock.instant(), wanted.plus(Duration.ofDays(3)), null), minutes).stream()
            .map(r -> r.getFirst().startAt()).filter(t -> !t.equals(wanted))
            .sorted(Comparator.comparing((Instant t) -> Duration.between(wanted, t).abs())).limit(3).sorted().map(Instant::toString).toList();
        return BusinessException.conflict("SLOT_TAKEN", "Khung " + VnTime.time(wanted) + " vừa có người đặt. Chọn giờ khác.", Map.of("nearest", nearest));
    }

    /** “Bác sĩ nào cũng được”: người có ít lịch nhất trong ngày và còn trống đúng giờ này. */
    private String leastBusy(String serviceId, Instant start) {
        LocalDate day = VnTime.date(start);
        Map<String, Integer> load = store.loadByDoctor(day);
        return catalog.doctors(new DoctorFilter("", null, serviceId, null, null, null), day.getYear()).stream()
            .filter(d -> {
                int minutes = d.services().stream().filter(s -> s.serviceId().equals(serviceId)).findFirst().orElseThrow().durationMin();
                return Slots.runs(store.takeable(d.id(), start, start.plus(Duration.ofHours(6)), null), minutes).stream().anyMatch(r -> r.getFirst().startAt().equals(start));
            })
            .min(Comparator.comparing((DoctorCard d) -> load.getOrDefault(d.id(), 0)).thenComparing(DoctorCard::id)).map(DoctorCard::id)
            .orElseThrow(() -> BusinessException.conflict("SLOT_TAKEN", "Không còn bác sĩ nào trống lúc " + VnTime.time(start) + ".", Map.of("nearest", List.of())));
    }

    private void requireFree(String patientId, Instant start, Instant end, String exceptId, int limit) {
        List<AppointmentView> upcoming = store.upcoming(patientId, clock.instant()).stream().filter(a -> !a.id().equals(exceptId)).toList();
        upcoming.stream().filter(a -> a.startAt().isBefore(end) && a.endAt().isAfter(start)).findFirst().ifPresent(a -> {
            throw BusinessException.conflict("OVERLAP", "Người khám đã có lịch " + a.code() + " lúc " + VnTime.full(a.startAt()) + ".", Map.of("appointmentId", a.id()));
        });
        if (upcoming.size() >= limit) {
            throw BusinessException.conflict("LIMIT", "Mỗi hồ sơ có tối đa " + limit + " lịch sắp tới.", Map.of("appointmentIds", upcoming.stream().map(AppointmentView::id).toList()));
        }
    }

    private void requireWindow(Instant start, ClinicSettings.Rules r) {
        if (start == null) throw BusinessException.invalid("INVALID", "Chọn giờ khám.");
        if (start.isBefore(clock.instant().plus(Duration.ofHours(r.minLeadHours())))) {
            throw BusinessException.invalid("TOO_LATE", "Cần đặt trước ít nhất " + r.minLeadHours() + " giờ. Gọi " + hotline() + " nếu bạn cần khám sớm hơn.");
        }
        if (VnTime.date(start).isAfter(VnTime.date(clock.instant()).plusDays(r.maxAheadDays()))) {
            throw BusinessException.invalid("TOO_FAR", "Chỉ đặt được trong " + r.maxAheadDays() + " ngày tới.");
        }
    }

    private void requireInTime(Appointment a, ClinicSettings.Rules r) {
        if (!BookingRules.canSelfChange(clock.instant(), a.startAt(), r.cancelHours())) {
            throw BusinessException.invalid("TOO_LATE", "Chỉ đổi hoặc hủy được trước giờ khám " + r.cancelHours() + " giờ. Gọi " + hotline() + " để được hỗ trợ.");
        }
    }

    private static void requirePrice(Long seen, long actual) {
        if (seen == null || seen != actual) {
            throw BusinessException.conflict("PRICE_CHANGED", "Giá hiện là " + String.format("%,d", actual).replace(',', '.') + "đ. Xác nhận lại để tiếp tục.", Map.of("price", actual));
        }
    }

    private OfferedService offer(String doctorId, String serviceId) {
        return catalog.offer(doctorId, serviceId).orElseThrow(() -> BusinessException.invalid("NOT_OFFERED", "Bác sĩ không thực hiện dịch vụ này."));
    }

    private static void check(Book c) {
        new Checks().that(c.patientId() != null, "patientId", "Chọn người khám.").that(c.serviceId() != null, "serviceId", "Chọn dịch vụ.")
            .that(c.startAt() != null, "startAt", "Chọn giờ khám.").optional(c.reason(), "reason", "Lý do khám", 500).done();
    }

    private void requireOwn(Actor actor, String id) {
        if (!store.ownedBy(id, actor.must(Role.PATIENT).userId())) throw BusinessException.notFound("lịch hẹn");
    }

    private Appointment lock(String id) { return store.lock(id).orElseThrow(() -> BusinessException.notFound("lịch hẹn")); }

    private Appointment lockWithPatient(String id) {
        patients.lock(store.find(id).orElseThrow(() -> BusinessException.notFound("lịch hẹn")).patientId());
        return lock(id);
    }

    private AppointmentView view(String id) { return store.view(id).orElseThrow(() -> BusinessException.notFound("lịch hẹn")); }

    private Ticket ticket(String id) { return ticket(view(id)); }

    private Ticket ticket(AppointmentView v) {
        ClinicSettings.Rules r = settings.load().rules();
        boolean inTime = BookingRules.canSelfChange(clock.instant(), v.startAt(), r.cancelHours());
        int left = Math.max(0, r.maxReschedules() - v.rescheduleCount());
        String qr = v.status().isUpcoming() || v.status() == AppointmentStatus.CHECKED_IN ? store.find(v.id()).orElseThrow().qrToken() : null;
        return new Ticket(v, qr, v.status().isUpcoming() && inTime && left > 0, v.status() == AppointmentStatus.PENDING || v.status() == AppointmentStatus.CONFIRMED && inTime,
            BookingRules.changeBefore(v.startAt(), r.cancelHours()), left, positions.apply(v.id()));
    }

    static BusinessException stale(AppointmentStatus now) {
        return BusinessException.conflict("WRONG_STATUS", "Lịch hẹn đang ở trạng thái “" + now.label + "”.", Map.of("status", now.name()));
    }

    private String hotline() { return settings.load().info().hotline(); }

    /** Dùng khi thư không tới được khách (QT-23). */
    public void undeliverable(String type, String appointmentId) {
        store.addCall(appointmentId, type, clock.instant());
    }
}
