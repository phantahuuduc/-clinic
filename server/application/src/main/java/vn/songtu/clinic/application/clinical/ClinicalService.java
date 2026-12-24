package vn.songtu.clinic.application.clinical;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import vn.songtu.clinic.application.booking.Appointment;
import vn.songtu.clinic.application.booking.in.AppointmentView;
import vn.songtu.clinic.application.booking.out.AppointmentStore;
import vn.songtu.clinic.application.booking.out.FollowUpLinks;
import vn.songtu.clinic.application.catalog.in.CatalogViews.Service;
import vn.songtu.clinic.application.catalog.in.CatalogViews.ServiceKind;
import vn.songtu.clinic.application.catalog.in.CatalogViews.Staff;
import vn.songtu.clinic.application.catalog.out.CatalogStore;
import vn.songtu.clinic.application.clinic.out.SettingsStore;
import vn.songtu.clinic.application.clinical.in.ClinicalUseCases;
import vn.songtu.clinic.application.clinical.in.ClinicalViews.*;
import vn.songtu.clinic.application.clinical.out.EncounterStore;
import vn.songtu.clinic.application.clinical.out.EncounterStore.Head;
import vn.songtu.clinic.application.clinical.out.FileStore;
import vn.songtu.clinic.application.clinical.out.LinkSigner;
import vn.songtu.clinic.application.clinical.out.PrescriptionPrinter;
import vn.songtu.clinic.application.identity.out.UserStore;
import vn.songtu.clinic.application.notification.Mail;
import vn.songtu.clinic.application.notification.out.Outbox;
import vn.songtu.clinic.application.patient.Patient;
import vn.songtu.clinic.application.patient.PatientService;
import vn.songtu.clinic.application.patient.in.PatientUseCases.MedicalNotes;
import vn.songtu.clinic.application.patient.in.PatientViews.Allergy;
import vn.songtu.clinic.application.patient.out.FieldCipher;
import vn.songtu.clinic.application.patient.out.PatientStore;
import vn.songtu.clinic.application.reception.Ticket;
import vn.songtu.clinic.application.reception.out.TicketStore;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.application.shared.Secrets;
import vn.songtu.clinic.application.shared.out.AuditTrail;
import vn.songtu.clinic.application.shared.out.Counters;
import vn.songtu.clinic.application.shared.out.UnitOfWork;
import vn.songtu.clinic.application.visit.VisitListener;
import vn.songtu.clinic.domain.booking.AppointmentStatus;
import vn.songtu.clinic.domain.clinical.AllergyCheck;
import vn.songtu.clinic.domain.clinical.DrugLine;
import vn.songtu.clinic.domain.clinical.FileKind;
import vn.songtu.clinic.domain.clinical.OrderStatus;
import vn.songtu.clinic.domain.clinical.Vitals;
import vn.songtu.clinic.domain.patient.AgeRules;
import vn.songtu.clinic.domain.reception.TicketStatus;
import vn.songtu.clinic.domain.shared.BusinessException;
import vn.songtu.clinic.domain.shared.BusinessException.Kind;
import vn.songtu.clinic.domain.shared.Checks;
import vn.songtu.clinic.domain.shared.Ids;
import vn.songtu.clinic.domain.shared.Text;
import vn.songtu.clinic.domain.shared.VnTime;

/** Phiếu khám, chỉ định, tệp, đơn thuốc, tái khám. */
public final class ClinicalService implements ClinicalUseCases, VisitListener {

    static final Duration LINK_TTL = Duration.ofMinutes(5);
    static final Duration GRANT_TTL = Duration.ofMinutes(30);
    private static final int REMIND_DAYS = 3;
    private static final int EXPIRE_DAYS = 14;

    private final EncounterStore store;
    private final AppointmentStore appointments;
    private final TicketStore tickets;
    private final PatientStore patients;
    private final PatientService patientService;
    private final CatalogStore catalog;
    private final UserStore users;
    private final SettingsStore settings;
    private final FileStore files;
    private final LinkSigner signer;
    private final PrescriptionPrinter printer;
    private final FieldCipher cipher;
    private final Outbox outbox;
    private final FollowUpLinks followUps;
    private final VisitListener billing;
    private final Counters counters;
    private final AuditTrail audit;
    private final UnitOfWork tx;
    private final Clock clock;
    private final String webUrl;

    public ClinicalService(EncounterStore store, AppointmentStore appointments, TicketStore tickets, PatientStore patients, PatientService patientService,
                           CatalogStore catalog, UserStore users, SettingsStore settings, FileStore files, LinkSigner signer, PrescriptionPrinter printer,
                           FieldCipher cipher, Outbox outbox, FollowUpLinks followUps, VisitListener billing, Counters counters, AuditTrail audit, UnitOfWork tx, Clock clock, String webUrl) {
        this.store = store;
        this.appointments = appointments;
        this.tickets = tickets;
        this.patients = patients;
        this.patientService = patientService;
        this.catalog = catalog;
        this.users = users;
        this.settings = settings;
        this.files = files;
        this.signer = signer;
        this.printer = printer;
        this.cipher = cipher;
        this.outbox = outbox;
        this.followUps = followUps;
        this.billing = billing;
        this.counters = counters;
        this.audit = audit;
        this.tx = tx;
        this.clock = clock;
        this.webUrl = webUrl;
    }

    // ---- Mốc của lượt khám

    /** Khách vào phòng: mở phiếu khám và tạo chỉ định 0đ cho từng dịch vụ trong gói (QT-16b). */
    @Override
    public void started(String appointmentId) {
        Appointment a = appointments.find(appointmentId).orElseThrow();
        Ticket t = tickets.ofAppointment(appointmentId).orElseThrow();
        String id = Ids.next();
        store.create(id, appointmentId, t.weightKg(), t.companionName(), clock.instant());
        for (String item : catalog.service(a.serviceId()).orElseThrow().itemIds()) {
            Service s = catalog.service(item).orElseThrow();
            store.addOrder(id, new Order(Ids.next(), s.id(), s.name(), 0, true, OrderStatus.ORDERED), clock.instant());
        }
    }

    /** Khách bỏ về thì đề nghị tái khám dẫn tới lịch này được đặt lại. */
    @Override
    public void abandoned(String appointmentId) { followUps.release(appointmentId); }

    // ---- Bác sĩ

    @Override
    public Encounter byAppointment(Actor actor, String appointmentId) {
        return encounter(actor, store.idByAppointment(appointmentId).orElseThrow(() -> BusinessException.notFound("phiếu khám")));
    }

    @Override
    public Encounter encounter(Actor actor, String id) {
        Head h = store.find(id).orElseThrow(() -> BusinessException.notFound("phiếu khám"));
        requireMaySee(actor, h.patientId());
        return view(h, actor);
    }

    /** QT-28: phiếu khám dở từ hôm trước không còn trong hàng đợi, bác sĩ vẫn phải thấy để hoàn tất thì quầy mới thu được tiền. */
    @Override
    public List<AppointmentView> unfinished(Actor actor) {
        return store.unfinished(doctorOf(actor), VnTime.startOf(today())).stream().map(id -> appointments.view(id).orElseThrow()).toList();
    }

    @Override
    public Encounter saveNotes(Actor actor, String id, int version, Notes raw) {
        Notes n = checked(raw);
        return tx.call(() -> {
            Head h = draft(actor, id);
            if (!store.saveNotes(id, version, n)) throw stale(h);
            return view(id, actor);
        });
    }

    @Override
    public Encounter addOrder(Actor actor, String id, String serviceId) {
        return tx.call(() -> {
            Head h = draft(actor, id);
            Service s = catalog.service(serviceId).filter(x -> x.kind() == ServiceKind.ADDON && !x.hidden())
                .orElseThrow(() -> BusinessException.invalid("NOT_AN_ADDON", "Chỉ chỉ định được dịch vụ cận lâm sàng đang mở."));
            store.addOrder(id, new Order(Ids.next(), s.id(), s.name(), s.price(), false, OrderStatus.ORDERED), clock.instant());
            billing.ordersChanged(h.appointmentId());
            return view(id, actor);
        });
    }

    @Override
    public Encounter setOrderStatus(Actor actor, String id, String orderId, OrderStatus status) {
        if (status == null) throw BusinessException.invalid("INVALID", "Chọn trạng thái chỉ định.");
        return tx.call(() -> {
            Head h = owned(actor, id);
            Order o = store.orders(id).stream().filter(x -> x.id().equals(orderId)).findFirst().orElseThrow(() -> BusinessException.notFound("chỉ định"));
            // Phiếu đã khóa thì chỉ còn báo “đã có kết quả”; không đổi được điều ảnh hưởng tới tiền.
            boolean lateResult = o.status() == OrderStatus.RESULT_LATER && status == OrderStatus.DONE;
            if (h.status() == EncounterStatus.COMPLETED && !lateResult) throw locked();
            store.setOrderStatus(orderId, status);
            if (h.status() == EncounterStatus.DRAFT) billing.ordersChanged(h.appointmentId());
            return view(id, actor);
        });
    }

    @Override
    public Encounter attach(Actor actor, String id, String orderId, String fileName, byte[] content, String reason) {
        if (content.length > FileKind.MAX_BYTES) throw BusinessException.of(Kind.TOO_LARGE, "FILE_TOO_LARGE", "Tệp vượt quá 10MB.");
        FileKind kind = FileKind.detect(content).orElseThrow(() -> BusinessException.of(Kind.UNSUPPORTED_FILE, "FILE_TYPE", "Chỉ nhận tệp PDF, JPG hoặc PNG."));
        String name = cleanName(fileName, kind);
        return tx.call(() -> {
            Head h = owned(actor, id);
            boolean late = h.status() == EncounterStatus.COMPLETED;
            if (late) new Checks().text(reason, "reason", "Lý do bổ sung", 300).done();
            if (store.files(id).size() >= FileKind.MAX_PER_VISIT) throw BusinessException.conflict("FILE_LIMIT", "Mỗi lượt khám có tối đa " + FileKind.MAX_PER_VISIT + " tệp.");
            if (orderId != null && store.orders(id).stream().noneMatch(o -> o.id().equals(orderId))) throw BusinessException.notFound("chỉ định");
            String fileId = Ids.next();
            String key = VnTime.date(clock.instant()).getYear() + "/" + Secrets.hash(Secrets.token()).substring(0, 40);
            files.put(key, content);
            store.addFile(fileId, id, orderId, key, name, kind.mime, content.length, sha256(content), clock.instant());
            if (late) {
                store.addAddendum(id, "Thêm tệp: " + name, Text.clean(reason), h.doctorId(), clock.instant());
                mail(h.patientId(), "LATE_FILE:" + fileId, "LATE_FILE", "Có thêm kết quả khám", "Bác sĩ vừa thêm tệp kết quả vào lượt khám của bạn. Đăng nhập để xem:\n" + webUrl + "/ho-so");
            }
            audit.record(actor, "FILE_ADDED", "encounter", id, Map.of("fileId", fileId));
            return view(id, actor);
        });
    }

    @Override
    public Encounter savePrescription(Actor actor, String id, PrescriptionForm form) {
        return tx.call(() -> {
            Head h = draft(actor, id);
            store.saveChildDetails(id, form.weightKg(), Text.cleanOrNull(form.companionName()));
            if (form.items() == null || form.items().isEmpty()) {
                store.deleteDraft(id);
                return view(id, actor);
            }
            checkPrescription(form);
            requireNoAllergy(form.items(), h.patientId());
            store.saveDraft(id, Ids.next(), form.longTerm(), Text.cleanOrNull(form.note()), form.items());
            return view(id, actor);
        });
    }

    /** SDS 3.5: tất cả trong một giao dịch, hỏng ở đâu thì không có gì xảy ra. */
    @Override
    public Encounter complete(Actor actor, String id, int version) {
        return tx.call(() -> {
            Head h = draft(actor, id);
            if (h.version() != version) throw stale(h);
            Notes n = h.notes();
            new Checks().that(n.diagnosis() != null && !n.diagnosis().isBlank(), "diagnosis", "Nhập chẩn đoán hoặc kết luận trước khi hoàn tất.").done();
            List<Order> open = store.orders(id).stream().filter(o -> o.status() == OrderStatus.ORDERED).toList();
            if (!open.isEmpty()) {
                throw BusinessException.conflict("OPEN_ORDERS", "Còn " + open.size() + " chỉ định chưa có kết quả. Chọn “kết quả gửi sau” hoặc “không thực hiện”.",
                    Map.of("orderIds", open.stream().map(Order::id).toList()));
            }
            Instant now = clock.instant();
            Prescription rx = store.prescriptions(id).stream().filter(p -> p.status() == PrescriptionStatus.DRAFT).findFirst().orElse(null);
            if (rx != null) {
                requireNoAllergy(rx.items(), h.patientId()); // dị ứng có thể vừa được khai thêm sau khi lưu đơn nháp
                requireChildDetails(h.patientId(), h.weightKg(), h.companionName());
                store.issue(rx.id(), prescriptionCode(now), now);
                auditOverrides(actor, rx.id(), rx.items());
            }
            if (!store.complete(id, version, now)) throw stale(h);
            Appointment a = appointments.lock(h.appointmentId()).orElseThrow();
            if (!appointments.transition(a.id(), AppointmentStatus.IN_PROGRESS, AppointmentStatus.COMPLETED)) throw locked();
            appointments.log(a.id(), "COMPLETE", AppointmentStatus.IN_PROGRESS, AppointmentStatus.COMPLETED, actor.userId(), null, now);
            Ticket t = tickets.ofAppointment(a.id()).orElseThrow();
            tickets.transition(t.id(), t.status(), TicketStatus.DONE);
            if (n.followUpDate() != null) store.addFollowUp(id, h.patientId(), h.doctorId(), a.serviceId(), n.followUpDate(), n.followUpNote());
            billing.completed(a.id());
            mail(h.patientId(), "RESULT_READY:" + id, "RESULT_READY", "Kết quả khám đã có", "Kết quả lượt khám của bạn đã có trên web. Đăng nhập để xem kết luận và tải đơn thuốc:\n"
                + webUrl + "/ho-so");
            audit.record(actor, "ENCOUNTER_COMPLETED", "encounter", id, Map.of());
            return view(id, actor);
        });
    }

    @Override
    public Encounter addAddendum(Actor actor, String id, String content, String reason) {
        new Checks().text(content, "content", "Nội dung bổ sung", 5000).text(reason, "reason", "Lý do bổ sung", 300).done();
        return tx.call(() -> {
            Head h = owned(actor, id);
            if (h.status() != EncounterStatus.COMPLETED) throw BusinessException.conflict("STILL_DRAFT", "Phiếu chưa khóa, sửa trực tiếp trên phiếu.");
            store.addAddendum(id, content.strip(), Text.clean(reason), h.doctorId(), clock.instant());
            audit.record(actor, "ADDENDUM_ADDED", "encounter", id, Map.of("reason", Text.clean(reason)));
            return view(id, actor);
        });
    }

    /** QT-15: đơn đã phát hành không sửa, chỉ thay bằng đơn mới. */
    @Override
    public Encounter replacePrescription(Actor actor, String prescriptionId, PrescriptionForm form, String reason) {
        new Checks().text(reason, "reason", "Lý do thay đơn", 300).that(form != null && form.items() != null && !form.items().isEmpty(), "items", "Đơn phải có ít nhất một thuốc.").done();
        checkPrescription(form);
        return tx.call(() -> {
            String id = store.encounterOfPrescription(prescriptionId).orElseThrow(() -> BusinessException.notFound("đơn thuốc"));
            Head h = owned(actor, id);
            Prescription old = store.prescriptions(id).stream().filter(p -> p.id().equals(prescriptionId)).findFirst().orElseThrow();
            if (old.status() != PrescriptionStatus.ISSUED) throw BusinessException.conflict("NOT_CURRENT", "Chỉ thay được đơn đang hiệu lực.");
            requireNoAllergy(form.items(), h.patientId());
            Double weight = form.weightKg() == null ? h.weightKg() : form.weightKg();
            String companion = Text.cleanOrNull(form.companionName()) == null ? h.companionName() : Text.clean(form.companionName());
            requireChildDetails(h.patientId(), weight, companion);
            store.saveChildDetails(id, weight, companion);
            String newId = Ids.next();
            store.saveDraft(id, newId, form.longTerm(), Text.cleanOrNull(form.note()), form.items());
            store.issue(newId, prescriptionCode(clock.instant()), clock.instant());
            store.markReplaced(prescriptionId, newId, Text.clean(reason));
            auditOverrides(actor, newId, form.items());
            audit.record(actor, "PRESCRIPTION_REPLACED", "prescription", newId, Map.of("replaces", prescriptionId, "reason", Text.clean(reason)));
            mail(h.patientId(), "RX_REPLACED:" + newId, "RX_REPLACED", "Đơn thuốc của bạn đã được thay", "Bác sĩ đã thay đơn thuốc " + old.code()
                + " bằng đơn mới. Vui lòng ngừng dùng đơn cũ và xem đơn mới tại:\n" + webUrl + "/ho-so");
            return view(id, actor);
        });
    }

    @Override
    public Encounter updateMedical(Actor actor, String id, MedicalNotes notes) {
        return tx.call(() -> {
            Head h = owned(actor, id);
            patientService.saveMedical(actor, patients.lock(h.patientId()).orElseThrow(), notes);
            return view(id, actor);
        });
    }

    @Override
    public List<HistoryItem> historyFor(Actor actor, String patientId) {
        requireMaySee(actor, patientId);
        return store.history(patientId);
    }

    // ---- Bệnh nhân

    @Override
    public List<HistoryItem> timeline(Actor actor, String patientId) {
        requireOwner(actor, patientId);
        return store.history(patientId);
    }

    @Override
    public Encounter result(Actor actor, String id) {
        Head h = store.find(id).filter(x -> x.status() == EncounterStatus.COMPLETED).orElseThrow(() -> BusinessException.notFound("kết quả khám"));
        requireOwner(actor, h.patientId());
        return view(h, actor);
    }

    @Override
    public List<FollowUp> followUps(Actor actor) { return store.openFollowUps(actor.must(Role.PATIENT).userId()); }

    // ---- Chủ phòng khám

    @Override
    public Instant breakGlass(Actor actor, String patientId, String reason) {
        actor.must(Role.ADMIN);
        new Checks().text(reason, "reason", "Lý do mở bệnh án", 300).that(reason == null || reason.strip().length() >= 10, "reason", "Ghi rõ lý do, ít nhất 10 ký tự.").done();
        return tx.call(() -> {
            patients.find(patientId).orElseThrow(() -> BusinessException.notFound("hồ sơ"));
            Instant until = clock.instant().plus(GRANT_TTL);
            store.grant(actor.userId(), patientId, Text.clean(reason), clock.instant(), until);
            audit.record(actor, "BREAK_GLASS", "patient", patientId, Map.of("reason", Text.clean(reason)));
            return until;
        });
    }

    // ---- Dùng chung

    @Override
    public SignedLink fileLink(Actor actor, String fileId) {
        EncounterStore.StoredFile f = store.file(fileId).orElseThrow(() -> BusinessException.notFound("tệp"));
        Head h = store.find(f.encounterId()).orElseThrow();
        if (actor.role() == Role.PATIENT) {
            requireOwner(actor, h.patientId());
            if (h.status() != EncounterStatus.COMPLETED) throw BusinessException.notFound("tệp");
        } else {
            requireMaySee(actor, h.patientId());
        }
        Instant until = clock.instant().plus(LINK_TTL);
        long expires = until.getEpochSecond();
        return new SignedLink("/api/v1/files/" + fileId + "?expires=" + expires + "&signature=" + signer.sign(fileId + ":" + expires), until);
    }

    @Override
    public Download download(String fileId, long expires, String signature) {
        if (!signer.verify(fileId + ":" + expires, signature) || clock.instant().getEpochSecond() > expires) {
            throw BusinessException.of(Kind.FORBIDDEN, "LINK_EXPIRED", "Liên kết đã hết hạn. Mở lại tệp từ hồ sơ khám.");
        }
        EncounterStore.StoredFile f = store.file(fileId).orElseThrow(() -> BusinessException.notFound("tệp"));
        return new Download(f.originalName(), f.mime(), files.get(f.storageKey()));
    }

    @Override
    public String prescriptionOf(Actor actor, String appointmentId) {
        actor.must(Role.RECEPTIONIST);
        return store.idByAppointment(appointmentId).flatMap(id -> store.prescriptions(id).stream().filter(p -> p.status() == PrescriptionStatus.ISSUED).findFirst())
            .map(Prescription::id).orElseThrow(() -> BusinessException.notFound("đơn thuốc"));
    }

    @Override
    public byte[] prescriptionPdf(Actor actor, String prescriptionId) {
        Head h = store.encounterOfPrescription(prescriptionId).flatMap(store::find).orElseThrow(() -> BusinessException.notFound("đơn thuốc"));
        Prescription rx = store.prescriptions(h.id()).stream().filter(p -> p.id().equals(prescriptionId) && p.status() != PrescriptionStatus.DRAFT).findFirst()
            .orElseThrow(() -> BusinessException.notFound("đơn thuốc"));
        switch (actor.role()) {
            case PATIENT -> requireOwner(actor, h.patientId());
            case RECEPTIONIST -> audit.record(actor, "PRESCRIPTION_PRINTED", "prescription", prescriptionId, Map.of());
            default -> requireMaySee(actor, h.patientId());
        }
        Patient p = patients.find(h.patientId()).orElseThrow();
        Staff doctor = catalog.staff().stream().filter(s -> s.doctor() != null && s.doctor().doctorId().equals(h.doctorId())).findFirst().orElseThrow();
        LocalDate day = VnTime.date(rx.issuedAt());
        boolean child = AgeRules.needsWeight(p.dob(), day);
        String gender = switch (p.gender()) { case MALE -> "Nam"; case FEMALE -> "Nữ"; case OTHER -> "Khác"; };
        return printer.print(new PrescriptionPrinter.Sheet(settings.load().info(), rx.code(), rx.issuedAt(), p.fullName(), p.code(), AgeRules.label(p.dob(), day), gender,
            p.identityEnc() == null ? null : cipher.decrypt(p.identityEnc()), p.address(), p.phone(), child ? h.weightKg() : null, child ? h.companionName() : null,
            h.notes().diagnosis(), rx.items(), rx.note(), h.notes().advice(), h.notes().followUpDate(), doctor.doctor().title(), doctor.fullName(),
            doctor.doctor().licenseNo(), rx.status() == PrescriptionStatus.REPLACED));
    }

    @Override
    public int sweepFollowUps() {
        LocalDate today = today();
        List<EncounterStore.DueFollowUp> due = store.followUpsToRemind(today, today.plusDays(REMIND_DAYS));
        for (EncounterStore.DueFollowUp f : due) {
            tx.run(() -> mail(f.patientId(), "FOLLOW_UP:" + f.id(), "FOLLOW_UP", "Nhắc tái khám ngày " + VnTime.date(f.suggestedDate()),
                "Bác sĩ hẹn bạn tái khám vào ngày " + VnTime.date(f.suggestedDate()) + ". Đặt lịch với bác sĩ đã khám tại:\n" + webUrl + "/dat-lich?tai-kham=" + f.id()));
        }
        return due.size() + tx.call(() -> store.expireFollowUps(today.minusDays(EXPIRE_DAYS)));
    }

    // ---- Kiểm tra

    private Notes checked(Notes n) {
        if (n == null) throw BusinessException.invalid("INVALID", "Thiếu nội dung phiếu khám.");
        Vitals v = n.vitals() == null ? Vitals.NONE : n.vitals();
        Checks c = new Checks().optional(n.symptoms(), "symptoms", "Lý do khám", 5000).optional(n.examination(), "examination", "Khám", 5000)
            .optional(n.diagnosis(), "diagnosis", "Chẩn đoán", 2000).optional(n.icd10(), "icd10", "Mã ICD-10", 60).optional(n.advice(), "advice", "Lời dặn", 2000)
            .optional(n.followUpNote(), "followUpNote", "Ghi chú tái khám", 300)
            .that(n.followUpDate() == null || n.followUpDate().isAfter(today()) && n.followUpDate().isBefore(today().plusYears(1)), "followUpDate", "Ngày tái khám phải sau hôm nay, trong vòng một năm.");
        v.check(c);
        c.done();
        return new Notes(v, n.symptoms(), n.examination(), n.diagnosis(), Text.cleanOrNull(n.icd10()), n.advice(), n.followUpDate(), Text.cleanOrNull(n.followUpNote()));
    }

    private static void checkPrescription(PrescriptionForm f) {
        Checks c = new Checks().that(f.items().size() <= 20, "items", "Một đơn có tối đa 20 thuốc.").optional(f.note(), "note", "Ghi chú", 500)
            .that(f.weightKg() == null || f.weightKg() > 0.5 && f.weightKg() < 300, "weightKg", "Cân nặng không hợp lệ.")
            .optional(f.companionName(), "companionName", "Người đưa khám", 100);
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < f.items().size(); i++) {
            DrugLine d = f.items().get(i);
            d.check(c, i, f.longTerm());
            // QT-29: hai dòng cùng một thuốc thì người bệnh uống gấp đôi mà không ai nhận ra.
            c.that(d.medicineId() == null || seen.add(d.medicineId()), "items[" + i + "].name", d.name() + " đã có trong đơn. Gộp liều vào một dòng.");
        }
        c.done();
    }

    /** QT-15b: trùng dị ứng thì chặn, trừ khi bác sĩ đã ghi lý do cho đúng dòng thuốc đó. */
    private void requireNoAllergy(List<DrugLine> items, String patientId) {
        List<String> known = patients.allergies(patientId).stream().map(Allergy::label).toList();
        List<Map<String, Object>> hits = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            DrugLine d = items.get(i);
            String hit = AllergyCheck.match(d, known).orElse(null);
            if (hit != null && (d.allergyReason() == null || d.allergyReason().isBlank())) hits.add(Map.of("index", i, "drug", d.name(), "allergy", hit));
        }
        if (!hits.isEmpty()) {
            throw new BusinessException(Kind.INVALID, "ALLERGY", hits.getFirst().get("drug") + " trùng dị ứng đã khai: " + hits.getFirst().get("allergy") + ".", Map.of(), Map.of("hits", hits));
        }
    }

    private void requireChildDetails(String patientId, Double weight, String companion) {
        if (!AgeRules.needsWeight(patients.find(patientId).orElseThrow().dob(), today())) return;
        new Checks().that(weight != null, "weightKg", "Trẻ dưới 72 tháng phải có cân nặng trên đơn.")
            .that(companion != null, "companionName", "Trẻ dưới 72 tháng phải có tên người đưa khám.").done();
    }

    /** Nhật ký ghi rằng có kê vượt cảnh báo và lý do, không ghi tên thuốc hay chất dị ứng. */
    private void auditOverrides(Actor actor, String prescriptionId, List<DrugLine> items) {
        items.stream().map(DrugLine::allergyReason).filter(Objects::nonNull).filter(r -> !r.isBlank())
            .forEach(r -> audit.record(actor, "ALLERGY_OVERRIDDEN", "prescription", prescriptionId, Map.of("reason", r)));
    }

    /** Chủ phòng khám không mặc nhiên xem được bệnh án (SRS mục 2). */
    private void requireMaySee(Actor actor, String patientId) {
        actor.must(Role.DOCTOR, Role.ADMIN);
        if (actor.role() == Role.ADMIN) {
            if (!store.granted(actor.userId(), patientId, clock.instant())) {
                throw BusinessException.of(Kind.FORBIDDEN, "NEEDS_BREAK_GLASS", "Cần mở bệnh án khẩn cấp và ghi lý do trước khi xem.");
            }
            return;
        }
        if (!store.doctorMaySee(doctorOf(actor), patientId, VnTime.startOf(today()), VnTime.startOf(today().plusDays(1)))) throw BusinessException.notFound("bệnh án");
    }

    private void requireOwner(Actor actor, String patientId) {
        String me = actor.must(Role.PATIENT).userId();
        patients.find(patientId).filter(p -> me.equals(p.ownerUserId())).orElseThrow(() -> BusinessException.notFound("hồ sơ"));
    }

    private Head owned(Actor actor, String id) {
        String doctorId = doctorOf(actor);
        return store.lock(id).filter(h -> h.doctorId().equals(doctorId)).orElseThrow(() -> BusinessException.notFound("phiếu khám"));
    }

    private Head draft(Actor actor, String id) {
        Head h = owned(actor, id);
        if (h.status() != EncounterStatus.DRAFT) throw locked();
        return h;
    }

    private String doctorOf(Actor actor) { return catalog.doctorIdOf(actor.must(Role.DOCTOR).userId()).orElseThrow(() -> BusinessException.notFound("bác sĩ")); }

    private Encounter view(String id, Actor actor) { return view(store.find(id).orElseThrow(), actor); }

    private Encounter view(Head h, Actor actor) {
        AppointmentView a = appointments.view(h.appointmentId()).orElseThrow();
        Patient p = patients.find(h.patientId()).orElseThrow();
        boolean mine = actor.role() == Role.DOCTOR && h.doctorId().equals(doctorOf(actor));
        List<Prescription> rx = store.prescriptions(h.id()).stream().filter(x -> mine || x.status() != PrescriptionStatus.DRAFT).toList();
        return new Encounter(h.id(), h.status(), h.version(), a, new PatientMedical(p.id(), p.code(), p.fullName(), p.dob(), AgeRules.label(p.dob(), today()), p.gender(),
            p.allergyStatus(), patients.allergies(p.id()), p.chronicNotes(), AgeRules.needsWeight(p.dob(), today())), h.notes(), h.weightKg(), h.companionName(),
            store.orders(h.id()), store.files(h.id()), rx, store.addenda(h.id()), h.completedAt(), mine && h.status() == EncounterStatus.DRAFT);
    }

    private void mail(String patientId, String key, String type, String subject, String text) {
        String owner = patients.find(patientId).orElseThrow().ownerUserId();
        if (owner == null) return;
        users.find(owner).ifPresent(u -> outbox.add(new Mail(key, type, u.email(), subject, "Chào " + u.fullName() + ",\n\n" + text + "\n\n" + settings.load().info().name(), null, clock.instant())));
    }

    private String prescriptionCode(Instant at) {
        int year = VnTime.date(at).getYear();
        return "DT-" + year + "-" + String.format("%06d", counters.next("prescription-" + year));
    }

    private static String cleanName(String raw, FileKind kind) {
        String base = raw == null ? "" : raw.replaceAll("^.*[/\\\\]", "").replaceAll("[\\p{Cntrl}\"<>|:*?]", "").replaceAll("\\.[A-Za-z0-9]{1,5}$", "").strip();
        String name = base.isEmpty() ? "ket-qua" : base.length() > 150 ? base.substring(0, 150) : base;
        return name + "." + kind.name().toLowerCase(java.util.Locale.ROOT);
    }

    private static String sha256(byte[] content) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(content));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static BusinessException stale(Head h) {
        return BusinessException.conflict("STALE", "Phiếu đã được sửa ở nơi khác. Xem bản mới rồi quyết định giữ bản nào.", Map.of("version", h.version()));
    }

    private static BusinessException locked() { return BusinessException.conflict("LOCKED", "Phiếu khám đã khóa. Dùng Bổ sung để thêm thông tin."); }

    private LocalDate today() { return VnTime.date(clock.instant()); }
}
