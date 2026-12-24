package vn.songtu.clinic.application.catalog;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import vn.songtu.clinic.application.catalog.in.CatalogUseCases;
import vn.songtu.clinic.application.catalog.in.CatalogViews.*;
import vn.songtu.clinic.application.catalog.out.CatalogStore;
import vn.songtu.clinic.application.clinic.out.SettingsStore;
import vn.songtu.clinic.application.identity.AccountService;
import vn.songtu.clinic.application.identity.User;
import vn.songtu.clinic.application.identity.out.UserStore;
import vn.songtu.clinic.application.schedule.Shift;
import vn.songtu.clinic.application.schedule.out.ShiftStore;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.application.shared.out.AuditTrail;
import vn.songtu.clinic.application.shared.out.UnitOfWork;
import vn.songtu.clinic.domain.clinic.ClinicSettings;
import vn.songtu.clinic.domain.shared.BusinessException;
import vn.songtu.clinic.domain.shared.Checks;
import vn.songtu.clinic.domain.shared.Ids;
import vn.songtu.clinic.domain.shared.Text;
import vn.songtu.clinic.domain.shared.VnTime;

public final class CatalogService implements CatalogUseCases {

    private static final long MAX_PRICE = 100_000_000;

    private final CatalogStore store;
    private final UserStore users;
    private final AccountService accounts;
    private final ShiftStore shifts;
    private final SettingsStore settings;
    private final AuditTrail audit;
    private final UnitOfWork tx;
    private final Clock clock;

    public CatalogService(CatalogStore store, UserStore users, AccountService accounts, ShiftStore shifts, SettingsStore settings, AuditTrail audit,
                          UnitOfWork tx, Clock clock) {
        this.store = store;
        this.users = users;
        this.accounts = accounts;
        this.shifts = shifts;
        this.settings = settings;
        this.audit = audit;
        this.tx = tx;
        this.clock = clock;
    }

    @Override
    public ClinicInfo clinic() {
        ClinicSettings s = settings.load();
        return new ClinicInfo(s.info().name(), s.info().address(), s.info().hotline(), s.info().email(), s.openingHours(),
            s.rules().cancelHours(), s.rules().minLeadHours(), s.rules().maxAheadDays(), s.info().policyVersion(), clock.instant());
    }

    @Override
    public List<Specialty> specialties(boolean includeHidden) { return store.specialties(includeHidden); }

    @Override
    public List<Service> services(boolean includeHidden) { return store.services(includeHidden); }

    @Override
    public List<DoctorCard> doctors(DoctorFilter f) {
        return store.doctors(new DoctorFilter(Text.searchable(f.q()), f.specialtyId(), f.serviceId(), f.priceMin(), f.priceMax(), f.date()), today().getYear());
    }

    @Override
    public DoctorCard doctor(String id) { return store.doctor(id, today().getYear()).orElseThrow(() -> BusinessException.notFound("bác sĩ")); }

    @Override
    public List<Room> rooms(Actor actor) {
        actor.must(Role.ADMIN, Role.RECEPTIONIST, Role.DOCTOR);
        return store.rooms();
    }

    @Override
    public List<Medicine> medicines(Actor actor, String q) {
        actor.must(Role.ADMIN, Role.DOCTOR);
        return store.medicines(Text.searchable(q), 50);
    }

    @Override
    public Specialty saveSpecialty(Actor actor, String id, Specialty b) {
        new Checks().text(b.name(), "name", "Tên chuyên khoa", 80).optional(b.description(), "description", "Mô tả", 300).done();
        Specialty s = new Specialty(id(id), Text.clean(b.name()), Text.cleanOrNull(b.description()), b.hidden());
        return save(actor, "specialties", s.id(), s.name(), () -> store.save(s), s);
    }

    @Override
    public Room saveRoom(Actor actor, String id, Room b) {
        new Checks().that(b.code() != null && b.code().matches("[A-Z0-9]{1,6}"), "code", "Mã phòng gồm 1 đến 6 chữ in hoa hoặc số.")
            .text(b.name(), "name", "Tên phòng", 80).that(b.kind() != null, "kind", "Chọn loại phòng.").done();
        Room r = new Room(id(id), b.code(), Text.clean(b.name()), b.kind(), b.hidden());
        if (r.hidden() && !shifts.overlapping("", r.id(), clock.instant(), Instant.parse("2999-01-01T00:00:00Z"), "").isEmpty()) {
            throw BusinessException.conflict("HAS_SHIFTS", "Phòng còn ca trực sắp tới. Hủy hoặc xếp lại các ca đó rồi mới ngừng dùng phòng.");
        }
        return save(actor, "rooms", r.id(), r.code(), () -> store.save(r), r);
    }

    @Override
    public Service saveService(Actor actor, String id, Service b) {
        List<String> items = b.itemIds() == null ? List.of() : b.itemIds().stream().distinct().toList();
        Set<String> addons = store.services(true).stream().filter(s -> s.kind() == ServiceKind.ADDON).map(Service::id).collect(Collectors.toSet());
        new Checks().text(b.name(), "name", "Tên dịch vụ", 120).optional(b.description(), "description", "Mô tả", 300)
            .that(b.kind() != null, "kind", "Chọn loại dịch vụ.")
            .that(b.price() >= 0 && b.price() <= MAX_PRICE, "price", "Giá từ 0 đến 100.000.000đ.")
            .that(b.durationMin() >= 5 && b.durationMin() <= 240, "durationMin", "Thời lượng từ 5 đến 240 phút.")
            .that(b.kind() == ServiceKind.ADDON || b.specialtyId() != null, "specialtyId", "Chọn chuyên khoa.")
            .that(b.kind() == ServiceKind.PACKAGE ? !items.isEmpty() : items.isEmpty(), "itemIds", "Chỉ gói khám mới có dịch vụ bên trong, và phải có ít nhất một.")
            .that(addons.containsAll(items), "itemIds", "Trong gói chỉ gồm dịch vụ cận lâm sàng.").done();
        Service s = new Service(id(id), b.specialtyId(), null, Text.clean(b.name()), Text.cleanOrNull(b.description()), b.kind(), b.price(), b.durationMin(), b.hidden(), items);
        Long oldPrice = id == null ? null : store.service(id).orElseThrow(() -> BusinessException.notFound("dịch vụ")).price();
        Service saved = save(actor, "services", s.id(), s.name(), () -> store.save(s), s);
        if (oldPrice != null && oldPrice != s.price()) {
            audit.record(actor, "SERVICE_PRICE_CHANGED", "services", s.id(), Map.of("from", oldPrice, "to", s.price()));
        }
        return saved;
    }

    @Override
    public Medicine saveMedicine(Actor actor, String id, Medicine b) {
        new Checks().text(b.name(), "name", "Tên thuốc", 120).text(b.ingredient(), "ingredient", "Hoạt chất", 200)
            .text(b.strength(), "strength", "Hàm lượng", 60).text(b.unit(), "unit", "Đơn vị", 20).text(b.route(), "route", "Đường dùng", 40).done();
        Medicine m = new Medicine(id(id), Text.clean(b.name()), Text.clean(b.ingredient()), Text.clean(b.strength()), Text.clean(b.unit()), Text.clean(b.route()), b.hidden());
        actor.must(Role.ADMIN);
        return tx.call(() -> {
            store.save(m);
            audit.record(actor, "CATALOG_SAVED", "medicines", m.id(), Map.of("name", m.name(), "hidden", m.hidden()));
            return m;
        });
    }

    @Override
    public List<Staff> staff(Actor actor) {
        actor.must(Role.ADMIN);
        return store.staff();
    }

    @Override
    public Staff createStaff(Actor actor, SaveStaff b) {
        actor.must(Role.ADMIN);
        String email = Text.email(b.email());
        checkStaff(b, new Checks().that(email != null, "email", "Email không hợp lệ.")
            .that(b.role() == Role.DOCTOR || b.role() == Role.RECEPTIONIST, "role", "Chọn Bác sĩ hoặc Lễ tân."));
        String phone = Text.phone(b.phone());
        return tx.call(() -> {
            if (users.emailTaken(email)) throw BusinessException.conflict("EMAIL_TAKEN", "Email này đã có tài khoản.");
            if (phone != null && users.phoneTaken(phone)) throw BusinessException.conflict("PHONE_TAKEN", "Số điện thoại này đã có tài khoản.");
            User u = new User(Ids.next(), email, phone, null, Text.clean(b.fullName()), b.role(), User.Status.INVITED, 0, null, null, 0);
            users.insert(u, clock.instant());
            if (b.role() == Role.DOCTOR) store.saveDoctor(u.id(), u.fullName(), b.doctor());
            accounts.invite(u);
            audit.record(actor, "STAFF_CREATED", "user", u.id(), Map.of("role", b.role()));
            return staffById(u.id());
        });
    }

    @Override
    public Staff updateStaff(Actor actor, String userId, SaveStaff b) {
        actor.must(Role.ADMIN);
        Staff old = staffById(userId);
        SaveStaff body = new SaveStaff(b.fullName(), old.email(), b.phone(), old.role(), b.doctor());
        checkStaff(body, new Checks());
        String phone = Text.phone(b.phone());
        return tx.call(() -> {
            if (phone != null && !phone.equals(old.phone()) && users.phoneTaken(phone)) {
                throw BusinessException.conflict("PHONE_TAKEN", "Số điện thoại này đã có tài khoản.");
            }
            store.updateUser(userId, Text.clean(b.fullName()), phone);
            if (old.role() == Role.DOCTOR) store.saveDoctor(userId, Text.clean(b.fullName()), b.doctor());
            audit.record(actor, "STAFF_UPDATED", "user", userId, Map.of());
            return staffById(userId);
        });
    }

    /** QT-A1: bác sĩ còn ca thì phải xử lý ca trước, để không lịch hẹn nào bị bỏ rơi. */
    @Override
    public void setStaffActive(Actor actor, String userId, boolean active) {
        actor.must(Role.ADMIN);
        tx.run(() -> {
            Staff s = staffById(userId);
            if (!active && s.doctor() != null) {
                shifts.lockDoctorAndRoom(s.doctor().doctorId(), "");
                int open = store.openVisits(s.doctor().doctorId());
                if (open > 0) throw BusinessException.conflict("HAS_OPEN_EXAM", "Bác sĩ còn " + open + " phiếu khám chưa hoàn tất. Khóa tài khoản lúc này thì không ai chốt được các phiếu đó.");
                List<Shift> upcoming = shifts.upcoming(s.doctor().doctorId(), clock.instant());
                if (!upcoming.isEmpty()) {
                    throw BusinessException.conflict("HAS_SHIFTS", "Bác sĩ còn " + upcoming.size() + " ca trực. Hủy và xử lý các ca này trước khi khóa tài khoản.",
                        Map.of("shifts", upcoming.stream().map(x -> Map.of("id", x.id(), "date", x.workDate().toString())).toList()));
                }
            }
            User u = users.find(userId).orElseThrow();
            users.setStatus(userId, !active ? User.Status.DISABLED : u.passwordHash() == null ? User.Status.INVITED : User.Status.ACTIVE);
            audit.record(actor, active ? "STAFF_ENABLED" : "STAFF_DISABLED", "user", userId, Map.of());
        });
    }

    @Override
    public void reinvite(Actor actor, String userId) {
        actor.must(Role.ADMIN);
        tx.run(() -> {
            staffById(userId);
            User u = users.find(userId).filter(x -> x.status() == User.Status.INVITED)
                .orElseThrow(() -> BusinessException.conflict("ALREADY_ACTIVE", "Nhân viên này đã đặt mật khẩu."));
            accounts.invite(u);
        });
    }

    @Override
    public ClinicSettings settings(Actor actor) {
        actor.must(Role.ADMIN, Role.RECEPTIONIST);
        return settings.load();
    }

    @Override
    public ClinicSettings saveSettings(Actor actor, ClinicSettings b) {
        actor.must(Role.ADMIN);
        if (b.info() == null || b.rules() == null || b.openingHours() == null) throw BusinessException.invalid("INVALID", "Thiếu phần cấu hình.");
        b.check();
        tx.run(() -> {
            ClinicSettings old = settings.load();
            settings.save(b, clock.instant());
            audit.record(actor, "SETTINGS_CHANGED", "settings", "clinic", Map.of("before", old.rules(), "after", b.rules()));
        });
        return b;
    }

    @Override
    public List<Holiday> holidays() { return shifts.holidays(today()); }

    private <T> T save(Actor actor, String table, String id, String name, Runnable write, T result) {
        actor.must(Role.ADMIN);
        return tx.call(() -> {
            if (store.nameTaken(table, name, id)) throw BusinessException.conflict("NAME_TAKEN", "“" + name + "” đã có trong danh mục.");
            write.run();
            audit.record(actor, "CATALOG_SAVED", table, id, Map.of("name", name));
            return result;
        });
    }

    private void checkStaff(SaveStaff b, Checks c) {
        c.text(b.fullName(), "fullName", "Họ tên", 100).that(Text.cleanOrNull(b.phone()) == null || Text.phone(b.phone()) != null, "phone", "Số điện thoại gồm 10 số.");
        if (b.role() == Role.DOCTOR) {
            StaffDoctor d = b.doctor();
            c.that(d != null, "doctor", "Thiếu thông tin chuyên môn.");
            if (d != null) {
                Set<String> bookable = store.services(true).stream().filter(s -> s.kind() != ServiceKind.ADDON).map(Service::id).collect(Collectors.toSet());
                List<ServicePrice> offered = d.services() == null ? List.of() : d.services();
                c.text(d.title(), "doctor.title", "Học hàm, học vị", 40).text(d.licenseNo(), "doctor.licenseNo", "Số chứng chỉ hành nghề", 40)
                    .that(d.specialtyId() != null, "doctor.specialtyId", "Chọn chuyên khoa.").optional(d.bio(), "doctor.bio", "Giới thiệu", 600)
                    .that(d.practisingSince() >= 1950 && d.practisingSince() <= today().getYear(), "doctor.practisingSince", "Năm bắt đầu hành nghề không hợp lệ.")
                    .that(!offered.isEmpty(), "doctor.services", "Chọn ít nhất một dịch vụ bác sĩ thực hiện.")
                    .that(offered.stream().allMatch(s -> bookable.contains(s.serviceId())), "doctor.services", "Dịch vụ không hợp lệ.")
                    .that(offered.stream().allMatch(s -> s.priceOverride() == null || s.priceOverride() >= 0 && s.priceOverride() <= MAX_PRICE), "doctor.services", "Giá riêng không hợp lệ.");
            }
        }
        c.done();
    }

    private Staff staffById(String id) {
        return store.staff().stream().filter(s -> s.id().equals(id)).findFirst().orElseThrow(() -> BusinessException.notFound("nhân viên"));
    }

    private static String id(String id) { return id == null ? Ids.next() : id; }

    private LocalDate today() { return VnTime.date(clock.instant()); }
}
