package vn.songtu.clinic.application.catalog.in;

import java.time.LocalDate;
import java.util.List;
import vn.songtu.clinic.application.catalog.in.CatalogViews.*;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.domain.clinic.ClinicSettings;

/** DM-01…03, QT-A1, QT-A2. Mọi thứ đã dùng chỉ ẩn, không xóa. {@code id} null là thêm mới. */
public interface CatalogUseCases {

    record DoctorFilter(String q, String specialtyId, String serviceId, Long priceMin, Long priceMax, LocalDate date) { }

    record SaveStaff(String fullName, String email, String phone, Role role, StaffDoctor doctor) { }

    record Holiday(LocalDate day, String name) { }

    /** Phần cấu hình công khai. @param now giờ máy chủ, để giao diện không phụ thuộc đồng hồ của khách */
    record ClinicInfo(String name, String address, String hotline, String email, java.util.Map<java.time.DayOfWeek, ClinicSettings.Hours> openingHours,
                      int cancelHours, int minLeadHours, int maxAheadDays, String policyVersion, java.time.Instant now) { }

    ClinicInfo clinic();

    List<Specialty> specialties(boolean includeHidden);

    List<Service> services(boolean includeHidden);

    List<DoctorCard> doctors(DoctorFilter filter);

    DoctorCard doctor(String id);

    List<Room> rooms(Actor actor);

    List<Medicine> medicines(Actor actor, String q);

    Specialty saveSpecialty(Actor actor, String id, Specialty body);

    Room saveRoom(Actor actor, String id, Room body);

    Service saveService(Actor actor, String id, Service body);

    Medicine saveMedicine(Actor actor, String id, Medicine body);

    List<Staff> staff(Actor actor);

    Staff createStaff(Actor actor, SaveStaff body);

    Staff updateStaff(Actor actor, String userId, SaveStaff body);

    void setStaffActive(Actor actor, String userId, boolean active);

    void reinvite(Actor actor, String userId);

    ClinicSettings settings(Actor actor);

    ClinicSettings saveSettings(Actor actor, ClinicSettings body);

    List<Holiday> holidays();
}
