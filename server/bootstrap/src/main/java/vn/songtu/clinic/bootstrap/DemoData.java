package vn.songtu.clinic.bootstrap;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import vn.songtu.clinic.application.billing.in.BillingUseCases;
import vn.songtu.clinic.application.billing.in.BillingUseCases.CloseShift;
import vn.songtu.clinic.application.billing.in.BillingUseCases.PaymentPart;
import vn.songtu.clinic.application.billing.in.BillingViews.InvoiceDetail;
import vn.songtu.clinic.application.billing.in.BillingViews.Method;
import vn.songtu.clinic.application.billing.in.BillingViews.RequestKind;
import vn.songtu.clinic.application.booking.in.BookingJobs;
import vn.songtu.clinic.application.booking.in.BookingUseCases;
import vn.songtu.clinic.application.booking.in.BookingUseCases.Book;
import vn.songtu.clinic.application.catalog.in.CatalogUseCases;
import vn.songtu.clinic.application.catalog.in.CatalogUseCases.SaveStaff;
import vn.songtu.clinic.application.catalog.in.CatalogViews.*;
import vn.songtu.clinic.application.clinical.in.ClinicalUseCases;
import vn.songtu.clinic.application.clinical.in.ClinicalUseCases.PrescriptionForm;
import vn.songtu.clinic.application.clinical.in.ClinicalViews.Encounter;
import vn.songtu.clinic.application.clinical.in.ClinicalViews.Notes;
import vn.songtu.clinic.application.identity.User;
import vn.songtu.clinic.application.identity.out.PasswordHasher;
import vn.songtu.clinic.application.identity.out.UserStore;
import vn.songtu.clinic.application.patient.PatientService;
import vn.songtu.clinic.application.patient.in.PatientUseCases.AddProfile;
import vn.songtu.clinic.application.patient.in.PatientUseCases.MedicalNotes;
import vn.songtu.clinic.application.patient.in.PatientViews.Allergy;
import vn.songtu.clinic.domain.patient.Relation;
import vn.songtu.clinic.application.reception.in.ReceptionUseCases;
import vn.songtu.clinic.application.reception.in.ReceptionUseCases.CheckIn;
import vn.songtu.clinic.application.reception.in.ReceptionUseCases.WalkIn;
import vn.songtu.clinic.application.report.out.ReportStore;
import vn.songtu.clinic.application.report.in.ReportUseCases.AuditFilter;
import vn.songtu.clinic.application.review.in.ReviewUseCases;
import vn.songtu.clinic.application.schedule.in.ScheduleUseCases;
import vn.songtu.clinic.application.schedule.in.ScheduleUseCases.CreateShifts;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.domain.clinical.DrugLine;
import vn.songtu.clinic.domain.clinical.OrderStatus;
import vn.songtu.clinic.domain.clinical.Vitals;
import vn.songtu.clinic.domain.patient.AllergyStatus;
import vn.songtu.clinic.domain.patient.Gender;
import vn.songtu.clinic.domain.patient.PatientForm;
import vn.songtu.clinic.domain.schedule.ShiftPlan;
import vn.songtu.clinic.domain.shared.Ids;
import vn.songtu.clinic.domain.shared.VnTime;

/**
 * Dữ liệu mẫu để trình bày và thử tay (DEMO=true). Mọi lượt khám đi qua đúng ca sử dụng như người thật thao tác,
 * nên hàng đợi, phiếu thu, báo cáo và nhật ký khớp nhau. Chỉ tạo khi cơ sở dữ liệu chưa có ai.
 */
@Component
@ConditionalOnProperty("clinic.demo")
class DemoData implements ApplicationRunner {

    static final String PASSWORD = "SongTu2026";

    private static final Logger LOG = LoggerFactory.getLogger(DemoData.class);
    private static final int DAYS_BACK = 14;
    private static final int PEOPLE = 96;
    private static final int PARENTS = 40;
    private static final LocalTime NOW = LocalTime.of(9, 20);

    private record Doctor(String id, Actor actor, String room, String service, long price, List<LocalTime> starts) { }

    /** @param self hồ sơ của chính chủ tài khoản
     *  @param child hồ sơ con, null nếu không có */
    private record Person(Actor actor, String name, String self, String child) { }

    private record Complaint(String symptoms, String diagnosis, String icd, String advice, String medicine, double morning, double evening, int days, String instruction) { }

    private final DemoClock clock;
    private final UserStore users;
    private final PasswordHasher hasher;
    private final CatalogUseCases catalog;
    private final ScheduleUseCases schedule;
    private final PatientService patients;
    private final BookingUseCases booking;
    private final BookingJobs jobs;
    private final ReceptionUseCases reception;
    private final ClinicalUseCases clinical;
    private final BillingUseCases billing;
    private final ReviewUseCases reviews;
    private final ReportStore reports;
    private final Random random = new Random(2026);
    private final Map<String, String> addons = new HashMap<>();
    private final Map<String, Medicine> medicines = new HashMap<>();
    private Actor admin;
    private Actor desk;

    DemoData(Clock clock, UserStore users, PasswordHasher hasher, CatalogUseCases catalog, ScheduleUseCases schedule, PatientService patients, BookingUseCases booking,
             BookingJobs jobs, ReceptionUseCases reception, ClinicalUseCases clinical, BillingUseCases billing, ReviewUseCases reviews, ReportStore reports) {
        this.clock = (DemoClock) clock;
        this.users = users;
        this.hasher = hasher;
        this.catalog = catalog;
        this.schedule = schedule;
        this.patients = patients;
        this.booking = booking;
        this.jobs = jobs;
        this.reception = reception;
        this.clinical = clinical;
        this.billing = billing;
        this.reviews = reviews;
        this.reports = reports;
    }

    @Override
    public void run(ApplicationArguments args) {
        LocalDate today = VnTime.date(Instant.now());
        if (today.getDayOfWeek() == DayOfWeek.SUNDAY) today = today.plusDays(1);
        Instant morning = VnTime.at(today, NOW);
        if (users.anyWithRole(Role.ADMIN)) {
            // Khởi động lại: đi tiếp từ thao tác cuối, không lùi giờ về trước dữ liệu đã có.
            Instant last = reports.auditLog(new AuditFilter(null, null, null, null, null, null), 0, 1).items().stream().findFirst().map(e -> e.at()).orElse(morning);
            clock.moveTo(last.isAfter(morning) ? last : morning);
            return;
        }
        long began = System.nanoTime();
        seed(today);
        clock.moveTo(morning);
        LOG.info("Đã tạo dữ liệu mẫu trong {} giây. Giờ mô phỏng {}. Mật khẩu chung cho mọi tài khoản mẫu: {}", (System.nanoTime() - began) / 1_000_000_000, VnTime.full(morning), PASSWORD);
    }

    private void seed(LocalDate today) {
        LocalDate first = today.minusDays(DAYS_BACK);
        at(first, LocalTime.of(6, 0));
        String hash = hasher.hash(PASSWORD);
        admin = user("chu@songtu.example", null, "Trịnh Hồng Phúc", Role.ADMIN, hash);
        desk = user("letan@songtu.example", null, "Ngô Kim Oanh", Role.RECEPTIONIST, hash);
        user("letan2@songtu.example", null, "Phan Đức Lộc", Role.RECEPTIONIST, hash);
        List<Doctor> doctors = clinic(first, today, hash);
        List<Person> people = people(hash);
        Person ha = people.getFirst();
        String khoi = patients.add(ha.actor(), new AddProfile(new PatientForm("Trần Minh Khôi", today.minusYears(4).minusDays(160), Gender.MALE, null, null, null, "Nguyễn Thu Hà"),
            Relation.CHILD, true, false, false)).id();
        String lanh = patients.add(ha.actor(), new AddProfile(new PatientForm("Nguyễn Thị Lành", LocalDate.of(1963, 9, 21), Gender.FEMALE, "0905550112", "079163000926", null, null),
            Relation.PARENT, true, false, false)).id();
        patients.updateMedical(ha.actor(), ha.self(), new MedicalNotes(AllergyStatus.NONE, List.of(), null));
        patients.updateMedical(ha.actor(), lanh, new MedicalNotes(AllergyStatus.HAS, List.of(new Allergy("Amoxicillin", "Nổi mẩn toàn thân")), "Tăng huyết áp"));

        LocalDate checkup = today.minusDays(5);
        if (checkup.getDayOfWeek() == DayOfWeek.SUNDAY) checkup = checkup.minusDays(1);
        int turn = 1;
        for (LocalDate day = first; day.isBefore(today); day = day.plusDays(1)) {
            if (day.getDayOfWeek() != DayOfWeek.SUNDAY) turn = workday(day, doctors, people, turn, day.equals(checkup) ? lanh : null);
        }
        now(today, doctors, people, turn, ha, khoi);
    }

    // ---- Danh mục

    private List<Doctor> clinic(LocalDate first, LocalDate today, String hash) {
        String[][] specialties = {{"Nội tổng quát", "Sốt, ho, đau bụng, huyết áp, đường huyết"}, {"Nhi", "Trẻ từ sơ sinh đến 15 tuổi"},
            {"Tai Mũi Họng", "Viêm họng, viêm xoang, ù tai, nghẹt mũi"}, {"Da liễu", "Mụn, dị ứng da, nấm, rụng tóc"}};
        List<String> spec = new ArrayList<>(), rooms = new ArrayList<>();
        for (int i = 0; i < specialties.length; i++) {
            spec.add(catalog.saveSpecialty(admin, null, new Specialty(null, specialties[i][0], specialties[i][1], false)).id());
            rooms.add(catalog.saveRoom(admin, null, new Room(null, "P" + (i + 1), "Phòng khám " + (i + 1), RoomKind.EXAM, false)).id());
        }
        catalog.saveRoom(admin, null, new Room(null, "CLS", "Phòng cận lâm sàng", RoomKind.LAB, false));
        addon("Siêu âm bụng", 180_000);
        addon("Công thức máu", 95_000);
        addon("Đường huyết", 40_000);
        addon("Nội soi tai mũi họng", 250_000);
        addon("Soi da", 150_000);
        String noi = service(spec.get(0), "Khám nội tổng quát", ServiceKind.EXAM, 200_000, 20, List.of());
        String goi = service(spec.get(0), "Gói khám sức khỏe tổng quát", ServiceKind.PACKAGE, 850_000, 60, List.of(addons.get("Công thức máu"), addons.get("Đường huyết"), addons.get("Siêu âm bụng")));
        String nhi = service(spec.get(1), "Khám nhi", ServiceKind.EXAM, 220_000, 20, List.of());
        String tmh = service(spec.get(2), "Khám tai mũi họng", ServiceKind.EXAM, 220_000, 20, List.of());
        String da = service(spec.get(3), "Khám da liễu", ServiceKind.EXAM, 250_000, 20, List.of());
        medicine("Paracetamol 500 mg", "Paracetamol", "500 mg", "viên", "Uống");
        medicine("Hapacol 150", "Paracetamol", "150 mg", "gói", "Uống");
        medicine("Amoxicillin 500 mg", "Amoxicillin", "500 mg", "viên", "Uống");
        medicine("Azithromycin 250 mg", "Azithromycin", "250 mg", "viên", "Uống");
        medicine("Cetirizin 10 mg", "Cetirizin", "10 mg", "viên", "Uống");
        medicine("Omeprazol 20 mg", "Omeprazol", "20 mg", "viên", "Uống");
        medicine("Amlodipin 5 mg", "Amlodipin", "5 mg", "viên", "Uống");
        medicine("Oresol", "Glucose và điện giải", "4,1 g", "gói", "Uống");
        medicine("Natri clorid 0,9% nhỏ mũi", "Natri clorid", "0,9%", "lọ", "Nhỏ mũi");
        medicine("Adapalen 0,1% gel", "Adapalen", "0,1%", "tuýp", "Bôi da");

        LocalTime am = LocalTime.of(7, 30), pm = LocalTime.of(13, 30), evening = LocalTime.of(17, 30);
        List<ServicePrice> internal = List.of(new ServicePrice(noi, null), new ServicePrice(goi, null));
        return List.of(
            doctor("Lê Thị Minh Châu", "BS.CKI", spec.get(0), 2009, "Tăng huyết áp, đái tháo đường, bệnh dạ dày", internal, rooms.get(0), noi, List.of(am), first, today, hash),
            doctor("Trần Quốc Vinh", "BS.CKII", spec.get(0), 2001, "Bệnh hô hấp, khám sức khỏe tổng quát", List.of(new ServicePrice(noi, 250_000L), new ServicePrice(goi, null)),
                rooms.get(0), noi, List.of(pm, evening), first, today, hash),
            doctor("Nguyễn Hoài An", "ThS.BS", spec.get(1), 2012, "Hô hấp nhi, dinh dưỡng, theo dõi tăng trưởng", List.of(new ServicePrice(nhi, null)), rooms.get(1), nhi, List.of(am), first, today, hash),
            doctor("Phạm Gia Bảo", "BS.CKI", spec.get(1), 2014, "Tiêu hóa nhi, dị ứng ở trẻ", List.of(new ServicePrice(nhi, null)), rooms.get(1), nhi, List.of(pm, evening), first, today, hash),
            doctor("Đỗ Thanh Tùng", "BS.CKI", spec.get(2), 2010, "Viêm xoang, viêm tai giữa, nội soi", List.of(new ServicePrice(tmh, null)), rooms.get(2), tmh, List.of(am, pm), first, today, hash),
            doctor("Vũ Ngọc Diệp", "ThS.BS", spec.get(3), 2013, "Mụn trứng cá, viêm da cơ địa, nấm da", List.of(new ServicePrice(da, null)), rooms.get(3), da, List.of(am, pm), first, today, hash));
    }

    private Doctor doctor(String name, String title, String specialty, int since, String bio, List<ServicePrice> services, String room, String main, List<LocalTime> starts,
                          LocalDate first, LocalDate today, String hash) {
        String[] words = vn.songtu.clinic.domain.shared.Text.searchable(name).split(" ");
        String email = "bs." + words[words.length - 1] + "@songtu.example";
        int no = 1200 + since;
        Staff s = catalog.createStaff(admin, new SaveStaff(name, email, null, Role.DOCTOR, new StaffDoctor(null, specialty, title, "00" + no + "/HCM-CCHN", bio, since, services)));
        users.setPassword(s.id(), hash);
        for (LocalTime start : starts) {
            LocalTime end = start.getHour() == 17 ? LocalTime.of(19, 30) : start.plusHours(4);
            // Mỗi lần xếp tối đa 8 tuần: hai tuần đã qua và bốn tuần tới.
            schedule.create(admin, new CreateShifts(new ShiftPlan(s.doctor().doctorId(), room, first, today.plusDays(28), EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.SATURDAY),
                start, end, 20, null), true, true));
        }
        long price = catalog.doctor(s.doctor().doctorId()).services().stream().filter(o -> o.serviceId().equals(main)).findFirst().orElseThrow().price();
        return new Doctor(s.doctor().doctorId(), new Actor(s.id(), Role.DOCTOR, "10.0.0.20"), room, main, price, starts);
    }

    private void addon(String name, long price) { addons.put(name, service(null, name, ServiceKind.ADDON, price, 15, List.of())); }

    private String service(String specialty, String name, ServiceKind kind, long price, int minutes, List<String> items) {
        return catalog.saveService(admin, null, new Service(null, specialty, null, name, null, kind, price, minutes, false, items)).id();
    }

    private void medicine(String name, String ingredient, String strength, String unit, String route) {
        medicines.put(name, catalog.saveMedicine(admin, null, new Medicine(null, name, ingredient, strength, unit, route, false)));
    }

    // ---- Người bệnh

    private Actor user(String email, String phone, String name, Role role, String hash) {
        String id = Ids.next();
        users.insert(new User(id, email, phone, hash, name, role, User.Status.ACTIVE, 0, null, null, 0), clock.instant());
        return new Actor(id, role, "10.0.0.10");
    }

    /** Người đầu tiên là tài khoản bệnh nhân để thử tay; những người sau ghép từ các phần tên. */
    private List<Person> people(String hash) {
        String[] family = {"Võ", "Huỳnh", "Đặng", "Lý", "Bùi", "Phan", "Tạ", "Mai", "Hồ", "Dương", "Châu", "Lâm", "Trương"};
        String[] men = {"Hữu Phước", "Văn Lộc", "Đình Khang", "Quang Huy", "Nhật Minh", "Công Đạt", "Xuân Trường"};
        String[] women = {"Mai Trâm", "Thị Cúc", "Ngọc Yến", "Thanh Thảo", "Khánh Linh", "Bích Phượng", "Hải Yến"};
        String[] small = {"Bảo Long", "An Nhiên", "Bảo Ngọc", "Gia Hân", "Minh Quân", "Khánh An", "Phúc Nguyên", "Tường Vy", "Gia Bảo", "Tuệ Lâm", "Đăng Khoa"};
        List<Person> out = new ArrayList<>();
        for (int i = 0; i <= PEOPLE; i++) {
            boolean woman = i % 2 == 0;
            String last = family[i * 5 % family.length];
            String name = i == 0 ? "Nguyễn Thu Hà" : last + " " + (woman ? women : men)[(i / 2 + i / family.length) % 7];
            String phone = "0905550" + String.format("%03d", 111 + i + (i > 0 ? 1 : 0));
            Actor actor = user(i == 0 ? "thuha@songtu.example" : "khach" + String.format("%02d", i) + "@songtu.example", phone, name, Role.PATIENT, hash);
            var self = patients.createSelf(actor, new PatientForm(name, LocalDate.of(1955 + (i * 13 + 37) % 50, 1 + i % 12, 1 + i % 28), woman ? Gender.FEMALE : Gender.MALE, phone,
                "0791" + String.format("%08d", 90_004_471 + i * 137), null, null));
            String child = i == 0 || i > PARENTS ? null : patients.add(actor, new AddProfile(new PatientForm((woman ? family[(i + 3) % family.length] : last) + " " + small[i % small.length],
                VnTime.date(clock.instant()).minusMonths(14 + i * 23L % 150), i % 4 < 2 ? Gender.FEMALE : Gender.MALE, null, null, null, name), Relation.CHILD, true, true, false)).id();
            out.add(new Person(actor, name, self.id(), child));
        }
        return out;
    }

    // ---- Ngày làm việc đã qua

    private int workday(LocalDate day, List<Doctor> doctors, List<Person> people, int turn, String followUpPatient) {
        at(day, LocalTime.of(7, 15));
        billing.openShift(desk, 1_000_000);
        // Một khách gọi hủy, thỉnh thoảng một khách không đến.
        Person cancels = people.get(turn % PEOPLE + 1);
        var cancelled = booking.bookByPhone(desk, book(cancels.self(), doctors.get(4), day, LocalTime.of(16, 50)), Ids.next());
        booking.cancel(desk, cancelled.id(), "Khách bận việc đột xuất", true);
        if (day.getDayOfWeek().getValue() % 2 == 0) booking.bookByPhone(desk, book(people.get(PEOPLE).self(), doctors.get(5), day, LocalTime.of(16, 30)), Ids.next());

        for (LocalTime block : List.of(LocalTime.of(7, 30), LocalTime.of(13, 30), LocalTime.of(17, 30))) {
            int minute = 0;
            for (int round = 0; round < 3; round++) {
                for (Doctor d : doctors) {
                    if (!d.starts().contains(block) || round == 2 && random.nextInt(3) > 0) continue;
                    Person p = pickFor(d, people, turn);
                    boolean mother = followUpPatient != null && round == 0 && block.getHour() == 7 && d == doctors.getFirst();
                    at(day, block.plusMinutes(minute += 6));
                    String visit = visit(d, p, mother ? followUpPatient : null, turn++);
                    if (!mother && random.nextInt(3) == 0) {
                        int stars = random.nextInt(5) == 0 ? 4 : 5;
                        reviews.write(p.actor(), visit, stars, stars == 5 ? pick("Bác sĩ hỏi kỹ, giải thích dễ hiểu.", "Đúng giờ hẹn, không phải chờ lâu.", "Khám nhẹ nhàng, dặn dò cẩn thận.", null) : "Khám tốt, chờ hơi lâu ở quầy.");
                    }
                }
            }
        }
        at(day, LocalTime.of(20, 30));
        jobs.markNoShows();
        var shift = billing.currentShift(desk);
        billing.closeShift(desk, new CloseShift(shift.expectedCash(), null, shift.unpaidInvoices() > 0 ? "Còn phiếu nợ, nhắc khách ở lần tới" : null));
        return turn;
    }

    /** @param mother hồ sơ khám thay cho {@code p}, có hẹn tái khám; null nếu là lượt thường */
    private String visit(Doctor d, Person p, String mother, int turn) {
        String appointment = mother == null ? walkIn(d, p) : reception.walkIn(desk, new WalkIn(mother, d.service(), d.id(), null, null, true), Ids.next()).appointmentId();
        reception.start(d.actor(), reception.callNext(d.actor()).id());
        finish(d, appointment, mother != null, turn);
        pay(billing.invoiceOfAppointment(desk, appointment), turn);
        return appointment;
    }

    private boolean isPaediatric(Doctor d) { return d.room().equals(roomOf(1)); }

    private Person pickFor(Doctor d, List<Person> people, int turn) { return people.get(turn % (isPaediatric(d) ? PARENTS : PEOPLE - 2) + 1); }

    private void finish(Doctor d, String appointment, boolean mother, int turn) {
        Complaint c = mother ? new Complaint("Nhức đầu buổi sáng, quên thuốc vài ngày", "Tăng huyết áp nguyên phát", "I10", "Đo huyết áp mỗi sáng, ăn nhạt.", "Amlodipin 5 mg", 1, 0, 14, "Uống sau ăn sáng") : complaint(d, turn);
        Encounter e = clinical.byAppointment(d.actor(), appointment);
        if (turn % 4 == 0) {
            String extra = addons.get(switch (d.room().equals(roomOf(2)) ? 2 : d.room().equals(roomOf(3)) ? 3 : 0) { case 2 -> "Nội soi tai mũi họng"; case 3 -> "Soi da"; default -> "Công thức máu"; });
            e = clinical.addOrder(d.actor(), e.id(), extra);
            e = clinical.setOrderStatus(d.actor(), e.id(), e.orders().getLast().id(), OrderStatus.DONE);
        }
        Medicine m = medicines.get(c.medicine());
        e = clinical.savePrescription(d.actor(), e.id(), new PrescriptionForm(List.of(new DrugLine(m.id(), m.name(), m.ingredient(), m.strength(), m.unit(), m.route(),
            c.morning(), 0, 0, c.evening(), c.days(), c.morning() + c.evening() == 0 ? 1 : null, c.instruction(), null)), false, null, e.weightKg(), e.companionName()));
        LocalDate back = mother ? VnTime.date(clock.instant()).plusDays(14) : null;
        e = clinical.saveNotes(d.actor(), e.id(), e.version(), new Notes(new Vitals(36.5 + turn % 5 * 0.2, 70 + turn % 20, mother ? 152 : 112 + turn % 14, mother ? 94 : 72 + turn % 9, 98, null, null),
            c.symptoms(), null, c.diagnosis(), c.icd(), c.advice(), back, back == null ? null : "Mang theo sổ đo huyết áp"));
        clinical.complete(d.actor(), e.id(), e.version());
    }

    private List<String> examRooms = List.of();

    private String roomOf(int index) {
        if (examRooms.isEmpty()) examRooms = catalog.rooms(admin).stream().filter(r -> r.kind() == RoomKind.EXAM).sorted(java.util.Comparator.comparing(Room::code)).map(Room::id).toList();
        return examRooms.get(index);
    }

    private Complaint complaint(Doctor d, int turn) {
        List<Complaint> l = d.room().equals(roomOf(0)) ? List.of(
                new Complaint("Đau thượng vị sau ăn, ợ chua", "Viêm dạ dày", "K29.7", "Ăn đúng giờ, hạn chế cà phê.", "Omeprazol 20 mg", 1, 0, 14, "Uống trước ăn sáng 30 phút"),
                new Complaint("Sốt nhẹ, mệt mỏi, đau cơ hai ngày", "Nhiễm siêu vi", "B34.9", "Nghỉ ngơi, uống nhiều nước.", "Paracetamol 500 mg", 1, 1, 3, "Uống khi sốt trên 38,5°C"))
            : d.room().equals(roomOf(1)) ? List.of(
                new Complaint("Ho, sổ mũi ba ngày", "Viêm hô hấp trên", "J06.9", "Rửa mũi ngày hai lần, uống đủ nước.", "Natri clorid 0,9% nhỏ mũi", 0, 0, 5, "Nhỏ mỗi bên 2 giọt, ngày 3 lần"),
                new Complaint("Đi ngoài phân lỏng, không sốt", "Tiêu chảy cấp", "A09", "Cho uống từng ngụm nhỏ, theo dõi tiểu ít.", "Oresol", 1, 1, 2, "Pha 1 gói với 200 ml nước"))
            : d.room().equals(roomOf(2)) ? List.of(
                new Complaint("Nghẹt mũi, nặng vùng trán", "Viêm mũi xoang cấp", "J01.9", "Rửa mũi bằng nước muối sinh lý.", "Cetirizin 10 mg", 0, 1, 7, "Uống buổi tối"),
                new Complaint("Đau họng, nuốt vướng", "Viêm họng cấp", "J02.9", "Súc họng nước muối, tránh đồ lạnh.", "Paracetamol 500 mg", 1, 1, 3, "Uống sau ăn"))
            : List.of(
                new Complaint("Mụn viêm vùng má, trán", "Mụn trứng cá thông thường", "L70.0", "Rửa mặt dịu nhẹ, chống nắng.", "Adapalen 0,1% gel", 0, 0, 30, "Bôi lớp mỏng buổi tối"),
                new Complaint("Ngứa, nổi mẩn hai cẳng tay", "Viêm da tiếp xúc dị ứng", "L23.9", "Tránh xà phòng mạnh.", "Cetirizin 10 mg", 0, 1, 7, "Uống buổi tối"));
        return l.get(turn / 6 % l.size());
    }

    /** Đa số trả đủ; khoảng một phần tám còn nợ. */
    private void pay(InvoiceDetail i, int turn) {
        long due = i.remaining();
        if (due == 0) return;
        List<PaymentPart> parts = turn % 40 == 7 ? List.of(new PaymentPart(Method.CASH, due / 2 / 10_000 * 10_000, null))
            : turn % 2 == 0 ? List.of(new PaymentPart(Method.TRANSFER, due, "FT" + (270_000_000L + turn * 7919L)))
            : List.of(new PaymentPart(Method.CASH, due, null));
        billing.pay(desk, i.invoice().id(), parts, Ids.next());
    }

    // ---- Buổi sáng hôm nay, đang dở dang

    private void now(LocalDate today, List<Doctor> doctors, List<Person> people, int turn, Person ha, String khoi) {
        at(today, LocalTime.of(7, 20));
        billing.openShift(desk, 1_000_000);
        Doctor an = doctors.get(2);
        booking.book(ha.actor(), book(khoi, an, today, LocalTime.of(10, 50)), Ids.next());
        booking.book(ha.actor(), book(ha.self(), doctors.get(4), nextWorkday(today.plusDays(2)), LocalTime.of(14, 10)), Ids.next());
        booking.book(people.get(82).actor(), book(people.get(82).self(), doctors.get(0), today, LocalTime.of(10, 10)), Ids.next());
        booking.book(people.get(83).actor(), book(people.get(83).self(), doctors.get(4), today, LocalTime.of(10, 30)), Ids.next());
        booking.book(people.get(84).actor(), book(people.get(84).self(), doctors.get(5), today, LocalTime.of(13, 50)), Ids.next());

        List<Doctor> working = doctors.stream().filter(d -> d.starts().contains(LocalTime.of(7, 30))).toList();
        int[] nextAdult = {60}, nextParent = {20};
        java.util.function.Function<Doctor, Person> next = d -> people.get(isPaediatric(d) ? nextParent[0]++ : nextAdult[0]++);
        int minute = 35;
        for (Doctor d : working) {
            at(today, LocalTime.of(7, 0).plusMinutes(minute += 9));
            visit(d, next.apply(d), null, turn++);
        }
        // Hai ca đã khám xong nhưng chưa ra quầy trả tiền, một phiếu xin giảm.
        for (int i = 0; i < 2; i++) {
            Doctor d = working.get(i);
            at(today, LocalTime.of(8, 30 + i * 6));
            var q = walkIn(d, next.apply(d));
            reception.start(d.actor(), reception.callNext(d.actor()).id());
            finish(d, q, false, 3 + i * 4);
            if (i == 1) billing.request(desk, billing.invoiceOfAppointment(desk, q).invoice().id(), RequestKind.DISCOUNT, 20_000, "Con của nhân viên phòng khám");
        }
        // Mỗi phòng một người đang khám, một hoặc hai người chờ.
        for (int round = 0; round < 3; round++) {
            for (int i = 0; i < working.size(); i++) {
                if (round == 2 && i > 1) continue;
                at(today, LocalTime.of(8, 45).plusMinutes(round * 9L + i * 2L));
                walkIn(working.get(i), next.apply(working.get(i)));
            }
            if (round == 0) for (Doctor d : working) reception.start(d.actor(), reception.callNext(d.actor()).id());
        }
        at(today, LocalTime.of(9, 12));
    }

    private String walkIn(Doctor d, Person p) {
        boolean child = isPaediatric(d) && p.child() != null;
        return reception.walkIn(desk, new WalkIn(child ? p.child() : p.self(), d.service(), d.id(), complaint(d, p.name().length() * 6).symptoms(),
            new CheckIn(null, null, child ? 9.0 + p.name().length() % 8 : null, child ? p.name() : null, null), true), Ids.next()).appointmentId();
    }

    private Book book(String patient, Doctor d, LocalDate day, LocalTime time) { return new Book(patient, d.service(), d.id(), VnTime.at(day, time), null, d.price(), null); }

    private static LocalDate nextWorkday(LocalDate d) { return d.getDayOfWeek() == DayOfWeek.SUNDAY ? d.plusDays(1) : d; }

    private String pick(String... of) { return of[random.nextInt(of.length)]; }

    private void at(LocalDate day, LocalTime time) { clock.moveTo(VnTime.at(day, time)); }
}
