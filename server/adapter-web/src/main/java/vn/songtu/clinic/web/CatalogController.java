package vn.songtu.clinic.web;

import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.songtu.clinic.application.catalog.in.CatalogUseCases;
import vn.songtu.clinic.application.catalog.in.CatalogUseCases.*;
import vn.songtu.clinic.application.catalog.in.CatalogViews.*;
import vn.songtu.clinic.application.schedule.in.ScheduleUseCases;
import vn.songtu.clinic.application.schedule.in.ScheduleUseCases.Availability;
import vn.songtu.clinic.application.schedule.in.ScheduleUseCases.CancelResult;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.domain.clinic.ClinicSettings;

@RestController
@RequestMapping("/api/v1")
public class CatalogController {

    record ActiveBody(boolean active) { }

    private final CatalogUseCases catalog;
    private final ScheduleUseCases schedule;

    public CatalogController(CatalogUseCases catalog, ScheduleUseCases schedule) {
        this.catalog = catalog;
        this.schedule = schedule;
    }

    // Công khai

    @GetMapping("/clinic")
    public ClinicInfo clinic() { return catalog.clinic(); }

    @GetMapping("/specialties")
    public List<Specialty> specialties() { return catalog.specialties(false); }

    @GetMapping("/services")
    public List<Service> services() { return catalog.services(false); }

    @GetMapping("/doctors")
    public List<DoctorCard> doctors(@RequestParam(value = "q", required = false) String q, @RequestParam(value = "specialty", required = false) String specialty,
                                    @RequestParam(value = "service", required = false) String service, @RequestParam(value = "priceMin", required = false) Long min,
                                    @RequestParam(value = "priceMax", required = false) Long max, @RequestParam(value = "date", required = false) LocalDate date) {
        return catalog.doctors(new DoctorFilter(q, blank(specialty), blank(service), min, max, date));
    }

    @GetMapping("/doctors/{id}")
    public DoctorCard doctor(@PathVariable("id") String id) { return catalog.doctor(id); }

    @GetMapping("/availability")
    public List<Availability> availability(@RequestParam("service") String service, @RequestParam(value = "doctor", required = false) String doctor,
                                           @RequestParam("from") LocalDate from, @RequestParam("to") LocalDate to) {
        return schedule.availability(service, blank(doctor), from, to, false);
    }

    @GetMapping("/holidays")
    public List<Holiday> holidays() { return catalog.holidays(); }

    // Nhân viên

    @GetMapping("/desk/availability")
    public List<Availability> deskAvailability(@RequestParam("service") String service, @RequestParam(value = "doctor", required = false) String doctor,
                                               @RequestParam("from") LocalDate from, @RequestParam("to") LocalDate to) {
        return schedule.availability(service, blank(doctor), from, to, true);
    }

    @GetMapping("/staff/rooms")
    public List<Room> rooms(Actor actor) { return catalog.rooms(actor); }

    @GetMapping("/staff/services")
    public List<Service> allServices(Actor actor) {
        actor.must(Role.ADMIN, Role.RECEPTIONIST, Role.DOCTOR);
        return catalog.services(true);
    }

    @GetMapping("/staff/specialties")
    public List<Specialty> allSpecialties(Actor actor) {
        actor.must(Role.ADMIN, Role.RECEPTIONIST, Role.DOCTOR);
        return catalog.specialties(true);
    }

    @GetMapping("/staff/medicines")
    public List<Medicine> medicines(Actor actor, @RequestParam(value = "q", required = false) String q) { return catalog.medicines(actor, q); }

    // Chủ phòng khám

    @PostMapping("/admin/specialties")
    @ResponseStatus(HttpStatus.CREATED)
    public Specialty addSpecialty(Actor actor, @RequestBody Specialty body) { return catalog.saveSpecialty(actor, null, body); }

    @PutMapping("/admin/specialties/{id}")
    public Specialty editSpecialty(Actor actor, @PathVariable("id") String id, @RequestBody Specialty body) { return catalog.saveSpecialty(actor, id, body); }

    @PostMapping("/admin/rooms")
    @ResponseStatus(HttpStatus.CREATED)
    public Room addRoom(Actor actor, @RequestBody Room body) { return catalog.saveRoom(actor, null, body); }

    @PutMapping("/admin/rooms/{id}")
    public Room editRoom(Actor actor, @PathVariable("id") String id, @RequestBody Room body) { return catalog.saveRoom(actor, id, body); }

    @PostMapping("/admin/services")
    @ResponseStatus(HttpStatus.CREATED)
    public Service addService(Actor actor, @RequestBody Service body) { return catalog.saveService(actor, null, body); }

    @PutMapping("/admin/services/{id}")
    public Service editService(Actor actor, @PathVariable("id") String id, @RequestBody Service body) { return catalog.saveService(actor, id, body); }

    @PostMapping("/admin/medicines")
    @ResponseStatus(HttpStatus.CREATED)
    public Medicine addMedicine(Actor actor, @RequestBody Medicine body) { return catalog.saveMedicine(actor, null, body); }

    @PutMapping("/admin/medicines/{id}")
    public Medicine editMedicine(Actor actor, @PathVariable("id") String id, @RequestBody Medicine body) { return catalog.saveMedicine(actor, id, body); }

    @GetMapping("/admin/staff")
    public List<Staff> staff(Actor actor) { return catalog.staff(actor); }

    @PostMapping("/admin/staff")
    @ResponseStatus(HttpStatus.CREATED)
    public Staff addStaff(Actor actor, @RequestBody SaveStaff body) { return catalog.createStaff(actor, body); }

    @PutMapping("/admin/staff/{id}")
    public Staff editStaff(Actor actor, @PathVariable("id") String id, @RequestBody SaveStaff body) { return catalog.updateStaff(actor, id, body); }

    @PostMapping("/admin/staff/{id}/active")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setActive(Actor actor, @PathVariable("id") String id, @RequestBody ActiveBody body) { catalog.setStaffActive(actor, id, body.active()); }

    @PostMapping("/admin/staff/{id}/invite")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void reinvite(Actor actor, @PathVariable("id") String id) { catalog.reinvite(actor, id); }

    @GetMapping("/admin/settings")
    public ClinicSettings settings(Actor actor) { return catalog.settings(actor); }

    @PutMapping("/admin/settings")
    public ClinicSettings saveSettings(Actor actor, @RequestBody ClinicSettings body) { return catalog.saveSettings(actor, body); }

    @PostMapping("/admin/holidays")
    @ResponseStatus(HttpStatus.CREATED)
    public List<CancelResult> addHoliday(Actor actor, @RequestBody Holiday body) { return schedule.addHoliday(actor, body); }

    @DeleteMapping("/admin/holidays/{day}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeHoliday(Actor actor, @PathVariable("day") LocalDate day) { schedule.removeHoliday(actor, day); }

    private static String blank(String s) { return s == null || s.isBlank() ? null : s; }
}
