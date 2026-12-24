package vn.songtu.clinic.application.catalog.in;

import java.util.List;
import vn.songtu.clinic.application.identity.User;
import vn.songtu.clinic.application.shared.Role;

public final class CatalogViews {

    private CatalogViews() { }

    public enum ServiceKind { EXAM, PACKAGE, ADDON }

    public enum RoomKind { EXAM, LAB }

    public record Specialty(String id, String name, String description, boolean hidden) { }

    public record Room(String id, String code, String name, RoomKind kind, boolean hidden) { }

    /** @param itemIds dịch vụ nằm trong gói; rỗng nếu không phải gói */
    public record Service(String id, String specialtyId, String specialtyName, String name, String description, ServiceKind kind, long price,
                          int durationMin, boolean hidden, List<String> itemIds) { }

    public record Medicine(String id, String name, String ingredient, String strength, String unit, String route, boolean hidden) { }

    /** Giá đã áp dụng mức riêng của bác sĩ nếu có. */
    public record OfferedService(String serviceId, String name, long price, int durationMin) { }

    public record DoctorCard(String id, String fullName, String title, String specialtyId, String specialtyName, String bio, int yearsPractising,
                             List<OfferedService> services, Double rating, int reviewCount) { }

    public record StaffDoctor(String doctorId, String specialtyId, String title, String licenseNo, String bio, int practisingSince,
                              List<ServicePrice> services) { }

    public record ServicePrice(String serviceId, Long priceOverride) { }

    /** @param doctor null nếu là lễ tân */
    public record Staff(String id, String fullName, String email, String phone, Role role, User.Status status, StaffDoctor doctor) { }
}
