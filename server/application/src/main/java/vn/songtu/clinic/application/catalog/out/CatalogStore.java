package vn.songtu.clinic.application.catalog.out;

import java.util.List;
import java.util.Optional;
import vn.songtu.clinic.application.catalog.in.CatalogUseCases.DoctorFilter;
import vn.songtu.clinic.application.catalog.in.CatalogViews.*;

public interface CatalogStore {

    List<Specialty> specialties(boolean includeHidden);

    List<Room> rooms();

    List<Service> services(boolean includeHidden);

    Optional<Service> service(String id);

    List<Medicine> medicines(String searchName, int limit);

    void save(Specialty s);

    void save(Room r);

    /** Ghi dịch vụ cùng danh sách trong gói. */
    void save(Service s);

    void save(Medicine m);

    /** Bác sĩ đang làm việc, đã lọc. */
    List<DoctorCard> doctors(DoctorFilter filter, int currentYear);

    Optional<DoctorCard> doctor(String id, int currentYear);

    /** Dịch vụ bác sĩ này làm, kèm giá hiện hành. Rỗng nếu bác sĩ hoặc dịch vụ đã ẩn. */
    Optional<OfferedService> offer(String doctorId, String serviceId);

    List<Staff> staff();

    /** Tên trùng, mã trùng thì trả về true. {@code table} là tên bảng danh mục. */
    boolean nameTaken(String table, String name, String exceptId);

    /** Số lượt đang khám dở của bác sĩ này, tính cả những ngày trước. */
    int openVisits(String doctorId);

    void updateUser(String userId, String fullName, String phone);

    void saveDoctor(String userId, String fullName, StaffDoctor d);

    Optional<String> doctorIdOf(String userId);
}
