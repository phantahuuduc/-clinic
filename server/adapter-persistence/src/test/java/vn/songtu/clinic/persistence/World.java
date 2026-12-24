package vn.songtu.clinic.persistence;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import org.junit.jupiter.api.Assertions;
import vn.songtu.clinic.application.billing.BillingService;
import vn.songtu.clinic.application.billing.out.ReceiptPrinter;
import vn.songtu.clinic.application.booking.BookingMails;
import vn.songtu.clinic.application.booking.BookingService;
import vn.songtu.clinic.application.booking.in.BookingUseCases.Book;
import vn.songtu.clinic.application.booking.in.BookingUseCases.Ticket;
import vn.songtu.clinic.application.catalog.CatalogService;
import vn.songtu.clinic.application.catalog.in.CatalogUseCases.SaveStaff;
import vn.songtu.clinic.application.catalog.in.CatalogViews.*;
import vn.songtu.clinic.application.clinical.ClinicalService;
import vn.songtu.clinic.application.clinical.in.ClinicalViews.Notes;
import vn.songtu.clinic.application.clinical.out.FileStore;
import vn.songtu.clinic.application.clinical.out.LinkSigner;
import vn.songtu.clinic.application.clinical.out.PrescriptionPrinter;
import vn.songtu.clinic.application.identity.AccountService;
import vn.songtu.clinic.application.identity.OneTimeCodes;
import vn.songtu.clinic.application.identity.User;
import vn.songtu.clinic.application.identity.in.AccountUseCases;
import vn.songtu.clinic.application.identity.out.AccessTokens;
import vn.songtu.clinic.application.identity.out.PasswordHasher;
import vn.songtu.clinic.application.notification.MailDispatcher;
import vn.songtu.clinic.application.notification.out.MailSender;
import vn.songtu.clinic.application.patient.PatientService;
import vn.songtu.clinic.application.patient.out.FieldCipher;
import vn.songtu.clinic.application.patient.in.PatientUseCases.DeskPatient;
import vn.songtu.clinic.application.reception.ReceptionService;
import vn.songtu.clinic.application.reception.in.ReceptionUseCases.CheckIn;
import vn.songtu.clinic.application.reception.in.ReceptionUseCases.WalkIn;
import vn.songtu.clinic.application.report.ReportService;
import vn.songtu.clinic.application.review.ReviewService;
import vn.songtu.clinic.application.schedule.ScheduleService;
import vn.songtu.clinic.application.schedule.in.ScheduleUseCases.CreateShifts;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.application.visit.VisitListener;
import vn.songtu.clinic.domain.clinic.ClinicSettings;
import vn.songtu.clinic.domain.patient.Gender;
import vn.songtu.clinic.domain.patient.PatientForm;
import vn.songtu.clinic.domain.schedule.ShiftPlan;
import vn.songtu.clinic.domain.shared.BusinessException;
import vn.songtu.clinic.domain.shared.Ids;
import vn.songtu.clinic.domain.shared.VnTime;

/** Cả hệ thống với MySQL thật, còn đồng hồ, thư và mã hóa là bản giả. */
final class World {

    /** Thứ hai, 04/01/2027, 08:00 giờ Việt Nam. */
    static final LocalDate MONDAY = LocalDate.of(2027, 1, 4);

    static final class TestClock extends Clock {
        private volatile Instant now = VnTime.at(MONDAY, LocalTime.of(8, 0));
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
        void at(LocalDate date, String time) { now = VnTime.at(date, LocalTime.parse(time)); }
        void plus(Duration d) { now = now.plus(d); }
    }

    record SentMail(String to, String subject, String body) { }

    static final class Mailbox implements MailSender {
        final List<SentMail> sent = new ArrayList<>();
        boolean broken;
        @Override public void send(String to, String subject, String body) {
            if (broken) throw new IllegalStateException("SMTP hỏng");
            sent.add(new SentMail(to, subject, body));
        }
        String lastTo(String to) { return sent.stream().filter(m -> m.to().equals(to)).reduce((a, b) -> b).orElseThrow().body(); }
    }

    private static final class PlainHasher implements PasswordHasher {
        @Override public String hash(String raw) { return "h:" + raw; }
        @Override public boolean matches(String raw, String hash) { return hash.equals("h:" + raw); }
    }

    private static final class PlainCipher implements FieldCipher {
        @Override public String encrypt(String plain) { return new StringBuilder(plain).reverse().toString(); }
        @Override public String decrypt(String cipher) { return encrypt(cipher); }
    }

    private final class PlainTokens implements AccessTokens {
        private final Map<String, Instant> expiry = new HashMap<>();
        @Override public String issue(Claims c, Instant expiresAt) {
            String t = c.userId() + "." + c.epoch();
            expiry.put(t, expiresAt);
            return t;
        }
        @Override public Optional<Claims> read(String t) {
            if (!expiry.containsKey(t) || !expiry.get(t).isAfter(clock.instant())) return Optional.empty();
            String[] p = t.split("\\.");
            return Optional.of(new Claims(p[0], Integer.parseInt(p[1])));
        }
    }

    { TestDb.empty(); }

    final Db db = TestDb.DB;
    final TestClock clock = new TestClock();
    final Mailbox mailbox = new Mailbox();
    final JdbcShared shared = new JdbcShared(db, clock);
    final JdbcIdentity.Users userStore = new JdbcIdentity.Users(db);
    final JdbcPatients patientStore = new JdbcPatients(db);
    final JdbcOutbox outbox = new JdbcOutbox(db);
    final OneTimeCodes codes = new OneTimeCodes(new JdbcIdentity.Codes(db), (k, n, w) -> { }, TestDb.TX, clock);
    final JdbcAppointments appointments = new JdbcAppointments(db);
    final PatientService patients = new PatientService(patientStore, appointments, new PlainCipher(), shared, codes, shared, shared, TestDb.TX, clock);
    final AccountService accounts = new AccountService(userStore, new JdbcIdentity.RefreshTokens(db), codes, new PlainHasher(), new PlainTokens(),
        patients, shared, outbox, (k, n, w) -> { }, shared, TestDb.TX, clock, "https://songtu.test");
    final List<String> undeliverable = new ArrayList<>();
    final MailDispatcher mails = new MailDispatcher(outbox, mailbox, (type, ref) -> undeliverable.add(type + ":" + ref), TestDb.TX, clock);

    final JdbcCatalog catalogStore = new JdbcCatalog(db);
    final JdbcShifts shiftStore = new JdbcShifts(db);
    final CatalogService catalog = new CatalogService(catalogStore, userStore, accounts, shiftStore, shared, shared, TestDb.TX, clock);
    int pendingInShift;
    final ScheduleService schedule = new ScheduleService(shiftStore, (shift, from) -> pendingInShift + appointments.active(shift, from), catalogStore, shared, shared, TestDb.TX, clock);

    final BookingMails bookingMails = new BookingMails(outbox, appointments, patientStore, userStore, shared, clock);
    final List<String> visitLog = new ArrayList<>();
    final Map<String, byte[]> disk = new HashMap<>();
    PrescriptionPrinter.Sheet printed;
    final JdbcEncounters encounters = new JdbcEncounters(db);
    ReceiptPrinter.Sheet receipt;
    final BillingService billing = new BillingService(new JdbcInvoices(db), appointments, encounters, appointments, shared, sheet -> { receipt = sheet; return new byte[] {1}; },
        shared, shared, TestDb.TX, clock);
    private final VisitListener billingLog = new VisitListener() {
        @Override public void ordersChanged(String id) { visitLog.add("ordersChanged"); }
        @Override public void completed(String id) { visitLog.add("completed"); }
    };
    final ClinicalService clinical = new ClinicalService(encounters, appointments, new JdbcTickets(db), patientStore, patients, catalogStore, userStore, shared,
        new FileStore() {
            @Override public void put(String key, byte[] content) { disk.put(key, content); }
            @Override public byte[] get(String key) { return disk.get(key); }
        }, new LinkSigner() {
            @Override public String sign(String value) { return "s" + value.hashCode(); }
            @Override public boolean verify(String value, String signature) { return sign(value).equals(signature); }
        }, sheet -> { printed = sheet; return new byte[] {1}; }, new PlainCipher(), outbox, encounters, VisitListener.all(billing, billingLog), shared, shared, TestDb.TX, clock, "https://songtu.test");
    final VisitListener visits = new VisitListener() {
        @Override public void checkedIn(String id) { visitLog.add("checkedIn"); }
        @Override public void started(String id) { visitLog.add("started"); clinical.started(id); }
        @Override public void abandoned(String id) { visitLog.add("abandoned"); clinical.abandoned(id); }
    };
    private final VisitListener everyone = VisitListener.all(visits, billing);
    final ReceptionService reception = new ReceptionService(new JdbcTickets(db), appointments, appointments, patientStore, patients, catalogStore, shiftStore, shared,
        billing, everyone, shared, TestDb.TX, clock);
    final BookingService booking = new BookingService(appointments, appointments, patientStore, catalogStore, shiftStore, shared, schedule::availability, bookingMails, reception::position, encounters,
        (k, n, win) -> { }, shared, TestDb.TX, clock);

    final ReviewService reviews = new ReviewService(new JdbcReviews(db), appointments, shared, TestDb.TX, clock);
    final ReportService reports = new ReportService(new JdbcReports(db));

    // Danh mục nhỏ: hai chuyên khoa, hai phòng, ba dịch vụ.
    final Actor admin = user(Role.ADMIN, "Chủ phòng khám");
    final Actor desk = user(Role.RECEPTIONIST, "Lê Thảo");
    final String noi = catalog.saveSpecialty(admin, null, new Specialty(null, "Nội tổng quát", null, false)).id();
    final String nhi = catalog.saveSpecialty(admin, null, new Specialty(null, "Nhi", null, false)).id();
    final String p1 = catalog.saveRoom(admin, null, new Room(null, "P1", "Phòng khám 1", RoomKind.EXAM, false)).id();
    final String p2 = catalog.saveRoom(admin, null, new Room(null, "P2", "Phòng khám 2", RoomKind.EXAM, false)).id();
    final String sieuAm = service("Siêu âm bụng", null, ServiceKind.ADDON, 220_000, 15);
    final String khamNoi = service("Khám nội", noi, ServiceKind.EXAM, 200_000, 30);
    final String goi = service("Gói tổng quát", noi, ServiceKind.PACKAGE, 900_000, 60, sieuAm);

    String service(String name, String specialty, ServiceKind kind, long price, int minutes, String... items) {
        return catalog.saveService(admin, null, new Service(null, specialty, null, name, null, kind, price, minutes, false, List.of(items))).id();
    }

    record Doctor(String id, Actor actor) { }

    Doctor doctor(String name, ServicePrice... services) {
        List<ServicePrice> offered = services.length > 0 ? List.of(services) : List.of(new ServicePrice(khamNoi, null), new ServicePrice(goi, null));
        String license = Ids.next();
        var staff = catalog.createStaff(admin, new SaveStaff(name, license.toLowerCase() + "@songtu.test", null, Role.DOCTOR,
            new StaffDoctor(null, noi, "BS.CKI", license, null, 2012, offered)));
        userStore.setPassword(staff.id(), "h:matkhau1");
        return new Doctor(staff.doctor().doctorId(), new Actor(staff.id(), Role.DOCTOR, "10.0.0.2"));
    }

    /** Công bố một ca, khung 30 phút. */
    String shift(Doctor d, String room, LocalDate day, String from, String to) {
        return schedule.create(admin, new CreateShifts(new ShiftPlan(d.id(), room, day, null, null, LocalTime.parse(from), LocalTime.parse(to), 30, null), true, false)).getFirst();
    }

    Book request(Actor who, World.Doctor d, LocalDate day, String time) {
        return new Book(selfProfile(who), khamNoi, d == null ? null : d.id(), at(day, time), null, 200_000L, null);
    }

    Ticket book(Actor who, World.Doctor d, LocalDate day, String time) { return booking.book(who, request(who, d, day, time), Ids.next()); }

    /** Hồ sơ tạo tại quầy. */
    String walkInProfile(String name, int years) {
        return patients.register(desk, new DeskPatient(new PatientForm(name, MONDAY.minusYears(years), Gender.OTHER, "0977" + String.format("%06d", Math.abs(name.hashCode()) % 1_000_000),
            null, null, years < 18 ? "Người nhà" : null), true, true, true)).id();
    }

    /** Tiếp đón ngay như khách vãng lai rồi đưa vào phòng khám; trả về lịch hẹn. */
    String inRoom(Doctor d, String patientId, String serviceId, Double weight, String companion) {
        var q = reception.walkIn(desk, new WalkIn(patientId, serviceId, d.id(), null, new CheckIn(null, null, weight, companion, null), true), Ids.next());
        reception.start(d.actor(), reception.callNext(d.actor()).id());
        return q.appointmentId();
    }

    /** Khám xong một lượt với khám nội 200.000đ; trả về lịch hẹn. */
    String finished(Doctor d, String patientId) {
        String a = inRoom(d, patientId, khamNoi, null, null);
        var e = clinical.byAppointment(d.actor(), a);
        e = clinical.saveNotes(d.actor(), e.id(), e.version(), new Notes(null, null, null, "Khỏe", null, null, null, null));
        clinical.complete(d.actor(), e.id(), e.version());
        return a;
    }

    void rules(java.util.function.UnaryOperator<ClinicSettings.Rules> change) {
        ClinicSettings s = shared.load();
        shared.save(new ClinicSettings(s.info(), s.openingHours(), change.apply(s.rules())), clock.instant());
    }

    static ClinicSettings.Rules manualConfirm(ClinicSettings.Rules r) {
        return new ClinicSettings.Rules(false, r.minLeadHours(), r.maxAheadDays(), r.maxUpcoming(), r.confirmHours(), r.noShowLimit(), r.cancelHours(),
            r.maxReschedules(), r.walkInLimit(), r.lateGraceMinutes(), r.earlyCheckInMinutes(), r.maxCalls(), r.maxProfiles());
    }

    static Instant at(LocalDate day, String time) { return VnTime.at(day, LocalTime.parse(time)); }

    Actor user(Role role, String name) {
        String id = Ids.next();
        userStore.insert(new User(id, id.toLowerCase() + "@songtu.test", null, "h:matkhau1", name, role, User.Status.ACTIVE, 0, null, null, 0), clock.instant());
        return new Actor(id, role, "10.0.0.1");
    }

    /** Đăng ký và xác minh như người dùng thật. */
    Actor patient(String name, String phone) {
        String email = phone + "@khach.test";
        accounts.register(new AccountUseCases.Register(email, phone, "matkhau1", name, LocalDate.of(1990, 5, 20), Gender.FEMALE, true), "1.2.3.4");
        var s = accounts.verify(email, otp(email), "1.2.3.4");
        return new Actor(s.me().id(), Role.PATIENT, "1.2.3.4");
    }

    String otp(String email) {
        mails.dispatch();
        return mailbox.lastTo(email).replaceAll("(?s).*?(\\d{6}).*", "$1");
    }

    String selfProfile(Actor actor) { return patients.mine(actor).getFirst().id(); }

    long count(String sql) { return db.sql(sql).count(); }

    static void refused(String code, Runnable action) {
        BusinessException e = Assertions.assertThrows(BusinessException.class, action::run);
        Assertions.assertEquals(code, e.code(), e.getMessage() + " " + e.fields());
    }

    static BusinessException refusal(Supplier<?> action) { return Assertions.assertThrows(BusinessException.class, action::get); }
}
