package vn.songtu.clinic.application.assistant;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import vn.songtu.clinic.application.assistant.in.AssistantUseCases.Card;
import vn.songtu.clinic.application.assistant.in.AssistantUseCases.CardKind;
import vn.songtu.clinic.application.assistant.in.AssistantUseCases.Chip;
import vn.songtu.clinic.application.assistant.in.AssistantUseCases.Item;
import vn.songtu.clinic.application.assistant.out.ChatModel.Param;
import vn.songtu.clinic.application.assistant.out.ChatModel.Tool;
import vn.songtu.clinic.application.booking.in.AppointmentView;
import vn.songtu.clinic.application.booking.in.BookingUseCases.Ticket;
import vn.songtu.clinic.application.booking.in.BookingUseCases;
import vn.songtu.clinic.application.catalog.in.CatalogUseCases.DoctorFilter;
import vn.songtu.clinic.application.catalog.in.CatalogUseCases;
import vn.songtu.clinic.application.catalog.in.CatalogViews.DoctorCard;
import vn.songtu.clinic.application.catalog.in.CatalogViews.OfferedService;
import vn.songtu.clinic.application.catalog.in.CatalogViews.Service;
import vn.songtu.clinic.application.catalog.in.CatalogViews.ServiceKind;
import vn.songtu.clinic.application.catalog.in.CatalogViews.Specialty;
import vn.songtu.clinic.application.clinical.in.ClinicalUseCases;
import vn.songtu.clinic.application.patient.in.PatientUseCases;
import vn.songtu.clinic.application.reception.in.ReceptionUseCases;
import vn.songtu.clinic.application.reception.in.ReceptionViews.QueueEntry;
import vn.songtu.clinic.application.report.in.ReportUseCases;
import vn.songtu.clinic.application.schedule.in.ScheduleUseCases.Availability;
import vn.songtu.clinic.application.schedule.in.ScheduleUseCases;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.domain.assistant.Question.Period;
import vn.songtu.clinic.domain.assistant.SpecialtyHint;
import vn.songtu.clinic.domain.billing.Dong;
import vn.songtu.clinic.domain.booking.AppointmentStatus;
import vn.songtu.clinic.domain.patient.Relation;
import vn.songtu.clinic.domain.reception.TicketStatus;
import vn.songtu.clinic.domain.report.Grouping;
import vn.songtu.clinic.domain.shared.Text;
import vn.songtu.clinic.domain.shared.VnTime;

/**
 * Những việc trợ lý tra được. Mọi công cụ chỉ đọc và đi qua đúng ca sử dụng có kiểm tra quyền của người đang hỏi,
 * nên câu hỏi dù khéo tới đâu cũng không lấy được dữ liệu của người khác.
 * Phần trả cho mô hình không có tên người bệnh; phần đầy đủ nằm ở thẻ gửi thẳng tới màn hình (TL-02).
 */
final class AssistantTools {

    /** @param facts dữ liệu cho mô hình đọc
     *  @param card thẻ hiện cho người dùng, null nếu không có gì để hiện */
    record Found(Object facts, Card card) { }

    private static final int DOCTORS_SHOWN = 3;
    private static final int TIMES_SHOWN = 5;
    private static final int MAX_DAYS = 14;
    private static final Map<DayOfWeek, String> DAYS = Map.of(DayOfWeek.MONDAY, "Thứ hai", DayOfWeek.TUESDAY, "Thứ ba", DayOfWeek.WEDNESDAY, "Thứ tư", DayOfWeek.THURSDAY, "Thứ năm",
        DayOfWeek.FRIDAY, "Thứ sáu", DayOfWeek.SATURDAY, "Thứ bảy", DayOfWeek.SUNDAY, "Chủ nhật");
    private static final Map<Relation, String> WHO = Map.of(Relation.SELF, "chính người đang hỏi", Relation.CHILD, "con", Relation.PARENT, "cha hoặc mẹ");

    private static final Param SPECIALTY = new Param("specialty", "Tên chuyên khoa đúng như trong danh sách của phòng khám", List.of());
    private static final Param FROM = new Param("from", "Ngày đầu, dạng YYYY-MM-DD", List.of());
    private static final Param TO = new Param("to", "Ngày cuối, dạng YYYY-MM-DD; cách ngày đầu tối đa 14 ngày", List.of());

    private final CatalogUseCases catalog;
    private final ScheduleUseCases schedule;
    private final BookingUseCases booking;
    private final PatientUseCases patients;
    private final ClinicalUseCases clinical;
    private final ReceptionUseCases reception;
    private final ReportUseCases reports;
    private final Clock clock;

    AssistantTools(CatalogUseCases catalog, ScheduleUseCases schedule, BookingUseCases booking, PatientUseCases patients, ClinicalUseCases clinical,
                   ReceptionUseCases reception, ReportUseCases reports, Clock clock) {
        this.catalog = catalog;
        this.schedule = schedule;
        this.booking = booking;
        this.patients = patients;
        this.clinical = clinical;
        this.reception = reception;
        this.reports = reports;
        this.clock = clock;
    }

    /** Danh sách công cụ theo vai của người đang hỏi. */
    List<Tool> forActor(Actor actor) {
        List<Tool> out = new ArrayList<>(List.of(
            new Tool("find_openings", "Tìm giờ khám còn trống. Gọi mỗi khi người dùng muốn đặt lịch, hỏi còn giờ không, hoặc kể triệu chứng và cần khám.",
                List.of(SPECIALTY, new Param("doctor", "Tên bác sĩ, nếu người dùng nêu", List.of()), FROM, TO, new Param("period", "Buổi trong ngày", List.of("MORNING", "AFTERNOON", "EVENING", "ANY")))),
            new Tool("show_doctors", "Hiện hồ sơ bác sĩ: chuyên môn, số năm hành nghề, phí khám, điểm đánh giá.", List.of(SPECIALTY, new Param("query", "Tên hoặc chuyên môn cần tìm", List.of()))),
            new Tool("show_services", "Hiện dịch vụ và gói khám kèm giá.", List.of(SPECIALTY))));
        if (actor == null || actor.role() == Role.PATIENT) {
            out.add(new Tool("my_appointments", "Xem lịch hẹn sắp tới, số thứ tự đang chờ và đề nghị tái khám của người đang hỏi. Gọi khi họ hỏi về lịch của mình, muốn đổi hoặc hủy.", List.of()));
        } else {
            out.add(new Tool("today_overview", "Số khách đang chờ, đang khám, đã xong hôm nay theo từng phòng.", List.of()));
        }
        if (actor != null && actor.role() == Role.ADMIN) out.add(new Tool("revenue", "Tiền thực thu, đã hoàn và còn nợ trong một khoảng ngày.", List.of(FROM, TO)));
        return List.copyOf(out);
    }

    Found run(Actor actor, String tool, Map<String, String> args) {
        return switch (tool) {
            case "find_openings" -> openings(specialty(args.get("specialty")), args.get("doctor"), date(args.get("from"), today()), date(args.get("to"), null), period(args.get("period")));
            case "show_doctors" -> doctors(specialty(args.get("specialty")), args.get("query"));
            case "show_services" -> services(specialty(args.get("specialty")));
            case "my_appointments" -> appointments(actor);
            case "today_overview" -> overview(actor);
            case "revenue" -> revenue(actor, date(args.get("from"), today().minusDays(29)), date(args.get("to"), today()));
            default -> new Found(Map.of("error", "Không có công cụ này"), null);
        };
    }

    // ---- Công khai

    Found openings(Specialty specialty, String doctorName, LocalDate wantedFrom, LocalDate wantedTo, Period period) {
        LocalDate from = wantedFrom.isBefore(today()) ? today() : wantedFrom;
        LocalDate to = wantedTo == null || wantedTo.isBefore(from) ? from.plusDays(wantedTo == null ? 7 : 0) : wantedTo;
        if (from.plusDays(MAX_DAYS).isBefore(to)) to = from.plusDays(MAX_DAYS);
        List<DoctorCard> doctors = catalog.doctors(new DoctorFilter(Text.cleanOrNull(doctorName), specialty == null ? null : specialty.id(), null, null, null, null));
        if (doctors.isEmpty()) return new Found(Map.of("result", "Không có bác sĩ nào khớp", "hint", "Bỏ tên bác sĩ hoặc đổi chuyên khoa"), null);

        record Option(DoctorCard doctor, OfferedService service, Availability day) { }
        List<Option> options = new ArrayList<>();
        Map<String, Service> services = catalog.services(false).stream().collect(Collectors.toMap(Service::id, s -> s));
        Map<String, List<Availability>> cache = new LinkedHashMap<>();
        for (DoctorCard d : doctors) {
            OfferedService main = main(d, services).orElse(null);
            if (main == null) continue;
            LocalDate until = to;
            cache.computeIfAbsent(main.serviceId(), s -> schedule.availability(s, null, from, until, false)).stream().filter(a -> a.doctorId().equals(d.id()))
                .map(a -> new Availability(a.doctorId(), a.doctorName(), a.date(), a.price(), a.starts().stream().filter(t -> period.contains(VnTime.local(t).toLocalTime())).toList()))
                .filter(a -> !a.starts().isEmpty()).findFirst().ifPresent(a -> options.add(new Option(d, main, a)));
        }
        options.sort(java.util.Comparator.comparing(o -> o.day().starts().getFirst()));
        if (options.isEmpty()) {
            boolean narrowed = period != Period.ANY || from.equals(to);
            return new Found(Map.of("result", "Kín lịch trong khoảng này", "from", from.toString(), "to", to.toString(), "hint", narrowed ? "Đề nghị buổi khác hoặc ngày khác" : "Đề nghị gọi hotline"), null);
        }
        List<Option> shown = options.stream().limit(DOCTORS_SHOWN).toList();
        List<Item> items = shown.stream().map(o -> new Item(o.doctor().title() + " " + o.doctor().fullName(), day(o.day().date()) + ", " + o.service().name().toLowerCase(Locale.ROOT) + " " + Dong.format(o.day().price()),
            "/bac-si/" + o.doctor().id(), o.day().starts().stream().limit(TIMES_SHOWN)
                .map(t -> new Chip(VnTime.time(t), "/dat-lich?dich-vu=" + o.service().serviceId() + "&bac-si=" + o.doctor().id() + "&gio=" + t)).toList())).toList();
        List<Map<String, Object>> facts = shown.stream().map(o -> Map.<String, Object>of("doctor", o.doctor().fullName(), "specialty", o.doctor().specialtyName(), "day", day(o.day().date()),
            "price", Dong.format(o.day().price()), "times", o.day().starts().stream().limit(TIMES_SHOWN).map(VnTime::time).toList(), "more_times", Math.max(0, o.day().starts().size() - TIMES_SHOWN))).toList();
        return new Found(facts, new Card(CardKind.OPENINGS, "Giờ còn trống", items));
    }

    Found doctors(Specialty specialty, String query) {
        List<DoctorCard> list = catalog.doctors(new DoctorFilter(Text.cleanOrNull(query), specialty == null ? null : specialty.id(), null, null, null, null));
        if (list.isEmpty()) return new Found(Map.of("result", "Không có bác sĩ nào khớp"), null);
        Map<String, Service> services = catalog.services(false).stream().collect(Collectors.toMap(Service::id, s -> s));
        List<Item> items = new ArrayList<>();
        List<String> facts = new ArrayList<>();
        for (DoctorCard d : list) {
            String fee = main(d, services).map(s -> Dong.format(s.price())).orElse("chưa có giá");
            String rating = d.rating() == null ? "chưa có đánh giá" : String.format(Locale.GERMAN, "%.1f sao, %d đánh giá", d.rating(), d.reviewCount());
            items.add(new Item(d.title() + " " + d.fullName(), d.specialtyName() + ", " + d.yearsPractising() + " năm hành nghề, " + rating + ". Phí khám " + fee, "/bac-si/" + d.id(), List.of()));
            facts.add(d.title() + " " + d.fullName() + ", " + d.specialtyName() + ", " + d.yearsPractising() + " năm, " + rating + ", phí " + fee + (d.bio() == null ? "" : ", " + d.bio()));
        }
        return new Found(facts, new Card(CardKind.DOCTORS, "Bác sĩ", items));
    }

    Found services(Specialty specialty) {
        List<Service> list = catalog.services(false).stream().filter(s -> s.kind() != ServiceKind.ADDON && (specialty == null || specialty.id().equals(s.specialtyId()))).toList();
        if (list.isEmpty()) return new Found(Map.of("result", "Không có dịch vụ nào khớp"), null);
        List<Item> items = list.stream().map(s -> new Item(s.name(), "Từ " + Dong.format(s.price()) + ", khoảng " + s.durationMin() + " phút", "/dat-lich?dich-vu=" + s.id(), List.of())).toList();
        return new Found(items.stream().map(i -> i.title() + ": " + i.note()).toList(), new Card(CardKind.SERVICES, "Dịch vụ và giá", items));
    }

    // ---- Của người đang hỏi

    Found appointments(Actor actor) {
        if (actor == null) return new Found(Map.of("result", "Chưa đăng nhập nên không xem được lịch hẹn"), new Card(CardKind.LOGIN, "Đăng nhập để xem lịch hẹn", List.of(new Item("Đăng nhập", null, "/dang-nhap?tiep=/lich-hen", List.of()))));
        Map<String, Relation> relations = patients.mine(actor).stream().collect(Collectors.toMap(p -> p.id(), p -> p.relation()));
        List<Item> items = new ArrayList<>();
        List<Object> facts = new ArrayList<>();
        for (Ticket t : booking.mine(actor).reversed()) { // gần nhất trước
            AppointmentView a = t.appointment();
            boolean here = a.status() == AppointmentStatus.CHECKED_IN || a.status() == AppointmentStatus.IN_PROGRESS;
            if (!a.status().isUpcoming() && !here) continue;
            List<Chip> chips = t.canReschedule() ? List.of(new Chip("Đổi giờ", "/lich-hen/" + a.id() + "/doi-gio")) : List.of();
            String queue = t.queue() == null || t.queue().status() != TicketStatus.WAITING ? "" : ". Số " + t.queue().label() + ", còn " + t.queue().ahead() + " người phía trước";
            items.add(new Item(a.patientName() + ", " + VnTime.time(a.startAt()) + " " + day(VnTime.date(a.startAt())).toLowerCase(Locale.ROOT), "Bác sĩ " + a.doctorName() + ", " + a.roomName().toLowerCase(Locale.ROOT) + ". " + a.status().label + queue, "/lich-hen", chips));
            facts.add(Map.of("for", WHO.getOrDefault(relations.get(a.patientId()), "người thân"), "time", VnTime.time(a.startAt()) + " " + day(VnTime.date(a.startAt())), "doctor", a.doctorName(), "status", a.status().label + queue,
                "can_reschedule_online", t.canReschedule(), "can_cancel_online", t.canCancel()));
        }
        for (var f : clinical.followUps(actor)) {
            String link = "/dat-lich?tai-kham=" + f.id();
            items.add(new Item(f.patientName() + " nên tái khám khoảng " + VnTime.date(f.suggestedDate()), "Bác sĩ " + f.doctorName(), link, List.of(new Chip("Chọn giờ", link))));
            facts.add(Map.of("follow_up_around", VnTime.date(f.suggestedDate()), "doctor", f.doctorName(), "booked", false));
        }
        if (items.isEmpty()) return new Found(Map.of("result", "Không có lịch hẹn sắp tới"), null);
        return new Found(facts, new Card(CardKind.APPOINTMENTS, "Lịch của bạn", items));
    }

    // ---- Nhân viên: chỉ có con số, không có tên người bệnh

    Found overview(Actor actor) {
        if (actor == null || actor.role() == Role.PATIENT) return new Found(Map.of("error", "Không có quyền"), null);
        Map<String, List<QueueEntry>> rooms = new LinkedHashMap<>();
        if (actor.role() == Role.DOCTOR) rooms.put("Phòng của bạn", reception.myQueue(actor));
        else reception.queues(actor).forEach(r -> rooms.put(r.roomName(), r.entries()));
        List<Item> items = rooms.entrySet().stream().map(e -> new Item(e.getKey(), count(e.getValue(), TicketStatus.WAITING, TicketStatus.CALLED, TicketStatus.WAITING_RESULT) + " đang chờ, "
            + count(e.getValue(), TicketStatus.IN_ROOM) + " đang khám, " + count(e.getValue(), TicketStatus.DONE) + " đã xong", actor.role() == Role.DOCTOR ? "/kham" : actor.role() == Role.RECEPTIONIST ? "/quay" : "/lich-kham", List.of())).toList();
        if (items.isEmpty()) return new Found(Map.of("result", "Hôm nay chưa có ca hay khách nào"), null);
        return new Found(items.stream().map(i -> i.title() + ": " + i.note()).toList(), new Card(CardKind.STATS, "Hôm nay", items));
    }

    Found revenue(Actor actor, LocalDate from, LocalDate to) {
        if (actor == null || actor.role() != Role.ADMIN) return new Found(Map.of("error", "Chỉ chủ phòng khám xem được doanh thu"), null);
        LocalDate until = to.isBefore(from) ? from : to;
        var r = reports.revenue(actor, from, until, Grouping.MONTH);
        List<Item> items = List.of(new Item("Thực thu " + Dong.format(r.sum().net()), "Tiền mặt " + Dong.format(r.sum().cash()) + ", chuyển khoản " + Dong.format(r.sum().transfer()) + ", đã hoàn " + Dong.format(r.sum().refunded()), "/bao-cao", List.of()),
            new Item("Khách còn nợ " + Dong.format(r.unpaid()), "Tính đến lúc này", "/bao-cao", List.of()));
        return new Found(items.stream().map(i -> i.title() + ". " + i.note()).toList(), new Card(CardKind.STATS, "Từ " + VnTime.date(from) + " đến " + VnTime.date(until), items));
    }

    // ---- Dùng chung

    /** Mô hình có thể viết lệch tên khoa, nên so không dấu rồi mới đoán từ lời kể. */
    Specialty specialty(String name) {
        String q = Text.searchable(name);
        if (q == null || q.isBlank()) return null;
        List<Specialty> all = catalog.specialties(false);
        return all.stream().filter(s -> Text.searchable(s.name()).equals(q)).findFirst().or(() -> hint(name)).orElse(null);
    }

    Optional<Specialty> hint(String message) {
        List<Specialty> all = catalog.specialties(false);
        return SpecialtyHint.of(message, all.stream().map(s -> new SpecialtyHint.Specialty(s.id(), s.name(), s.description())).toList())
            .flatMap(h -> all.stream().filter(s -> s.id().equals(h.id())).findFirst());
    }

    String specialtyNames() { return catalog.specialties(false).stream().map(Specialty::name).collect(Collectors.joining(", ")); }

    String doctorNames() {
        return catalog.doctors(new DoctorFilter(null, null, null, null, null, null)).stream().map(d -> d.fullName() + " (" + d.specialtyName() + ")").collect(Collectors.joining(", "));
    }

    /** Họ tên bác sĩ được nhắc tới, nếu có. */
    Optional<String> doctorIn(String message) {
        return SpecialtyHint.doctor(message, catalog.doctors(new DoctorFilter(null, null, null, null, null, null)).stream().map(DoctorCard::fullName).toList());
    }

    private static Optional<OfferedService> main(DoctorCard d, Map<String, Service> services) {
        return d.services().stream().filter(s -> services.get(s.serviceId()) != null && services.get(s.serviceId()).kind() == ServiceKind.EXAM).findFirst().or(() -> d.services().stream().findFirst());
    }

    static String day(LocalDate d) { return DAYS.get(d.getDayOfWeek()) + " " + VnTime.date(d); }

    private static long count(List<QueueEntry> list, TicketStatus... wanted) { return list.stream().filter(e -> List.of(wanted).contains(e.status())).count(); }

    private static Period period(String raw) {
        try {
            return raw == null || raw.isBlank() ? Period.ANY : Period.valueOf(raw.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException notListed) {
            return Period.ANY;
        }
    }

    private static LocalDate date(String raw, LocalDate otherwise) {
        try {
            return raw == null || raw.isBlank() ? otherwise : LocalDate.parse(raw.strip());
        } catch (DateTimeParseException notADate) {
            return otherwise;
        }
    }

    private LocalDate today() { return VnTime.date(clock.instant()); }
}
