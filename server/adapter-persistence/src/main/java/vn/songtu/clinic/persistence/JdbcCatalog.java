package vn.songtu.clinic.persistence;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import vn.songtu.clinic.application.catalog.in.CatalogUseCases.DoctorFilter;
import vn.songtu.clinic.application.catalog.in.CatalogViews.*;
import vn.songtu.clinic.application.catalog.out.CatalogStore;
import vn.songtu.clinic.application.identity.User;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.domain.shared.Ids;
import vn.songtu.clinic.domain.shared.Text;
import vn.songtu.clinic.domain.shared.VnTime;

public final class JdbcCatalog implements CatalogStore {

    private record ServiceRow(String id, String specialtyId, String specialtyName, String name, String description, ServiceKind kind, long price, int durationMin, boolean hidden) { }
    private record Item(String packageId, String serviceId) { }
    private record DoctorRow(String id, String fullName, String title, String specialtyId, String specialtyName, String bio, int practisingSince) { }
    private record Rating(String doctorId, Double average, int total) { }
    private record Offer(String doctorId, String serviceId, String name, long price, int durationMin) { }
    private record StaffRow(String id, String fullName, String email, String phone, Role role, User.Status status, String doctorId, String specialtyId,
                            String title, String licenseNo, String bio, Integer practisingSince) { }
    private record Price(String doctorId, String serviceId, Long priceOverride) { }

    private static final String OFFER = """
        SELECT ds.doctor_id, s.id AS service_id, s.name, COALESCE(ds.price_override, s.price) AS price, s.duration_min
          FROM doctor_services ds JOIN services s ON s.id = ds.service_id AND NOT s.hidden
          JOIN doctors d ON d.id = ds.doctor_id JOIN users u ON u.id = d.user_id AND u.status <> 'DISABLED'""";

    private final Db db;

    public JdbcCatalog(Db db) { this.db = db; }

    @Override
    public List<Specialty> specialties(boolean includeHidden) {
        return db.sql("SELECT * FROM specialties WHERE :all OR NOT hidden ORDER BY id").p("all", includeHidden).list(Specialty.class);
    }

    @Override
    public List<Room> rooms() { return db.sql("SELECT * FROM rooms ORDER BY code").list(Room.class); }

    @Override
    public List<Service> services(boolean includeHidden) {
        Map<String, List<String>> items = db.sql("SELECT * FROM package_items").list(Item.class).stream()
            .collect(Collectors.groupingBy(Item::packageId, Collectors.mapping(Item::serviceId, Collectors.toList())));
        return db.sql("SELECT s.*, sp.name AS specialty_name FROM services s LEFT JOIN specialties sp ON sp.id = s.specialty_id WHERE :all OR NOT s.hidden ORDER BY s.kind, s.id")
            .p("all", includeHidden).list(ServiceRow.class).stream()
            .map(r -> new Service(r.id(), r.specialtyId(), r.specialtyName(), r.name(), r.description(), r.kind(), r.price(), r.durationMin(), r.hidden(), items.getOrDefault(r.id(), List.of())))
            .toList();
    }

    @Override
    public Optional<Service> service(String id) { return services(true).stream().filter(s -> s.id().equals(id)).findFirst(); }

    @Override
    public List<Medicine> medicines(String q, int limit) {
        return db.sql("SELECT * FROM medicines WHERE search_name LIKE :q ORDER BY hidden, name, strength LIMIT :n").p("q", like(q)).p("n", limit).list(Medicine.class);
    }

    @Override
    public void save(Specialty s) {
        db.sql("INSERT INTO specialties (id, name, description, hidden) VALUES (:id, :name, :d, :h) AS n ON DUPLICATE KEY UPDATE name = n.name, description = n.description, hidden = n.hidden")
            .p("id", s.id()).p("name", s.name()).p("d", s.description()).p("h", s.hidden()).update();
    }

    @Override
    public void save(Room r) {
        db.sql("INSERT INTO rooms (id, code, name, kind, hidden) VALUES (:id, :code, :name, :kind, :h) AS n ON DUPLICATE KEY UPDATE code = n.code, name = n.name, kind = n.kind, hidden = n.hidden")
            .p("id", r.id()).p("code", r.code()).p("name", r.name()).p("kind", r.kind()).p("h", r.hidden()).update();
    }

    @Override
    public void save(Service s) {
        db.sql("""
                INSERT INTO services (id, specialty_id, name, description, kind, price, duration_min, hidden)
                VALUES (:id, :sp, :name, :d, :kind, :price, :min, :h) AS n
                ON DUPLICATE KEY UPDATE specialty_id = n.specialty_id, name = n.name, description = n.description, kind = n.kind, price = n.price,
                                        duration_min = n.duration_min, hidden = n.hidden""")
            .p("id", s.id()).p("sp", s.specialtyId()).p("name", s.name()).p("d", s.description()).p("kind", s.kind()).p("price", s.price())
            .p("min", s.durationMin()).p("h", s.hidden()).update();
        db.sql("DELETE FROM package_items WHERE package_id = :id").p("id", s.id()).update();
        s.itemIds().forEach(item -> db.insert("package_items", "package_id", s.id(), "service_id", item));
    }

    @Override
    public void save(Medicine m) {
        db.sql("""
                INSERT INTO medicines (id, name, search_name, ingredient, strength, unit, route, hidden) VALUES (:id, :name, :search, :ing, :str, :unit, :route, :h) AS n
                ON DUPLICATE KEY UPDATE name = n.name, search_name = n.search_name, ingredient = n.ingredient, strength = n.strength, unit = n.unit, route = n.route, hidden = n.hidden""")
            .p("id", m.id()).p("name", m.name()).p("search", Text.searchable(m.name() + " " + m.ingredient())).p("ing", m.ingredient()).p("str", m.strength())
            .p("unit", m.unit()).p("route", m.route()).p("h", m.hidden()).update();
    }

    @Override
    public List<DoctorCard> doctors(DoctorFilter f, int year) {
        LocalDate day = f.date() == null ? LocalDate.EPOCH : f.date();
        List<DoctorRow> rows = db.sql("""
                SELECT d.id, u.full_name, d.title, d.specialty_id, sp.name AS specialty_name, d.bio, d.practising_since
                  FROM doctors d JOIN users u ON u.id = d.user_id AND u.status <> 'DISABLED' JOIN specialties sp ON sp.id = d.specialty_id
                 WHERE d.search_name LIKE :q AND (:sp IS NULL OR d.specialty_id = :sp)
                   AND EXISTS (SELECT 1 FROM doctor_services ds JOIN services s ON s.id = ds.service_id AND NOT s.hidden
                                WHERE ds.doctor_id = d.id AND (:sv IS NULL OR s.id = :sv)
                                  AND COALESCE(ds.price_override, s.price) BETWEEN :min AND :max)
                   AND (:anyDay OR EXISTS (SELECT 1 FROM time_slots t WHERE t.doctor_id = d.id AND t.status = 'OPEN' AND t.start_at >= :dayStart AND t.start_at < :dayEnd))
                 ORDER BY sp.id, d.id""")
            .p("q", like(f.q())).p("sp", f.specialtyId()).p("sv", f.serviceId()).p("min", f.priceMin() == null ? 0 : f.priceMin())
            .p("max", f.priceMax() == null ? Long.MAX_VALUE : f.priceMax()).p("anyDay", f.date() == null)
            .p("dayStart", VnTime.startOf(day)).p("dayEnd", VnTime.startOf(day.plusDays(1))).list(DoctorRow.class);
        return cards(rows, year);
    }

    @Override
    public Optional<DoctorCard> doctor(String id, int year) {
        return cards(db.sql("""
                SELECT d.id, u.full_name, d.title, d.specialty_id, sp.name AS specialty_name, d.bio, d.practising_since
                  FROM doctors d JOIN users u ON u.id = d.user_id AND u.status <> 'DISABLED' JOIN specialties sp ON sp.id = d.specialty_id WHERE d.id = :id""")
            .p("id", id).list(DoctorRow.class), year).stream().findFirst();
    }

    private List<DoctorCard> cards(List<DoctorRow> rows, int year) {
        if (rows.isEmpty()) return List.of();
        Map<String, List<OfferedService>> offers = db.sql(OFFER + " WHERE ds.doctor_id IN (:ids) ORDER BY s.kind, price").p("ids", rows.stream().map(DoctorRow::id).toList())
            .list(Offer.class).stream().collect(Collectors.groupingBy(Offer::doctorId,
                Collectors.mapping(o -> new OfferedService(o.serviceId(), o.name(), o.price(), o.durationMin()), Collectors.toList())));
        // QT-21: đánh giá bị ẩn nội dung vẫn tính điểm.
        Map<String, Rating> ratings = db.sql("SELECT doctor_id, ROUND(AVG(stars), 1) AS average, COUNT(*) AS total FROM reviews WHERE doctor_id IN (:ids) GROUP BY doctor_id")
            .p("ids", rows.stream().map(DoctorRow::id).toList()).list(Rating.class).stream().collect(Collectors.toMap(Rating::doctorId, r -> r));
        List<DoctorCard> out = new ArrayList<>();
        for (DoctorRow r : rows) {
            Rating rating = ratings.getOrDefault(r.id(), new Rating(r.id(), null, 0));
            out.add(new DoctorCard(r.id(), r.fullName(), r.title(), r.specialtyId(), r.specialtyName(), r.bio(), Math.max(0, year - r.practisingSince()),
                offers.getOrDefault(r.id(), List.of()), rating.average(), rating.total()));
        }
        return out;
    }

    @Override
    public Optional<OfferedService> offer(String doctorId, String serviceId) {
        return db.sql(OFFER + " WHERE ds.doctor_id = :d AND ds.service_id = :s").p("d", doctorId).p("s", serviceId).one(OfferedService.class);
    }

    @Override
    public int openVisits(String doctorId) {
        return (int) db.sql("SELECT COUNT(*) FROM appointments WHERE doctor_id = :d AND status = 'IN_PROGRESS'").p("d", doctorId).count();
    }

    @Override
    public List<Staff> staff() {
        Map<String, List<ServicePrice>> prices = db.sql("SELECT * FROM doctor_services").list(Price.class).stream()
            .collect(Collectors.groupingBy(Price::doctorId, Collectors.mapping(p -> new ServicePrice(p.serviceId(), p.priceOverride()), Collectors.toList())));
        return db.sql("""
                SELECT u.id, u.full_name, u.email, u.phone, u.role, u.status, d.id AS doctor_id, d.specialty_id, d.title, d.license_no, d.bio, d.practising_since
                  FROM users u LEFT JOIN doctors d ON d.user_id = u.id WHERE u.role IN ('DOCTOR', 'RECEPTIONIST') ORDER BY u.role, u.id""")
            .list(StaffRow.class).stream().map(r -> new Staff(r.id(), r.fullName(), r.email(), r.phone(), r.role(), r.status(), r.doctorId() == null ? null
                : new StaffDoctor(r.doctorId(), r.specialtyId(), r.title(), r.licenseNo(), r.bio(), r.practisingSince(), prices.getOrDefault(r.doctorId(), List.of())))).toList();
    }

    @Override
    public boolean nameTaken(String table, String name, String exceptId) {
        String column = table.equals("rooms") ? "code" : "name";
        return db.sql("SELECT 1 FROM " + table + " WHERE " + column + " = :v AND id <> :id").p("v", name).p("id", exceptId).exists();
    }

    @Override
    public void updateUser(String userId, String fullName, String phone) {
        db.sql("UPDATE users SET full_name = :n, phone = :p WHERE id = :id").p("n", fullName).p("p", phone).p("id", userId).update();
    }

    @Override
    public void saveDoctor(String userId, String fullName, StaffDoctor d) {
        String id = doctorIdOf(userId).orElseGet(Ids::next);
        db.sql("""
                INSERT INTO doctors (id, user_id, specialty_id, title, search_name, license_no, bio, practising_since) VALUES (:id, :u, :sp, :t, :n, :l, :b, :y) AS n
                ON DUPLICATE KEY UPDATE specialty_id = n.specialty_id, title = n.title, search_name = n.search_name, license_no = n.license_no, bio = n.bio, practising_since = n.practising_since""")
            .p("id", id).p("u", userId).p("sp", d.specialtyId()).p("t", Text.clean(d.title())).p("n", Text.searchable(fullName)).p("l", Text.clean(d.licenseNo()))
            .p("b", Text.cleanOrNull(d.bio())).p("y", d.practisingSince()).update();
        db.sql("DELETE FROM doctor_services WHERE doctor_id = :id").p("id", id).update();
        d.services().forEach(s -> db.insert("doctor_services", "doctor_id", id, "service_id", s.serviceId(), "price_override", s.priceOverride()));
    }

    @Override
    public Optional<String> doctorIdOf(String userId) { return db.sql("SELECT id FROM doctors WHERE user_id = :u").p("u", userId).one(String.class); }

    private static String like(String q) { return "%" + q.replaceAll("[%_\\\\]", "") + "%"; }
}
