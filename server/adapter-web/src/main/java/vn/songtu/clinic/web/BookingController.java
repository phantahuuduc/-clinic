package vn.songtu.clinic.web;

import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.songtu.clinic.application.booking.in.AppointmentView;
import vn.songtu.clinic.application.booking.in.BookingUseCases;
import vn.songtu.clinic.application.booking.in.BookingUseCases.*;
import vn.songtu.clinic.application.schedule.in.ScheduleUseCases.Availability;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Page;
import vn.songtu.clinic.domain.booking.AppointmentStatus;

@RestController
@RequestMapping("/api/v1")
public class BookingController {

    static final String KEY = "Idempotency-Key";

    record ReasonBody(String reason) { }
    record DeskCancelBody(String reason, boolean byPatient) { }
    record CallBody(CallResult result, String note) { }

    private final BookingUseCases booking;

    public BookingController(BookingUseCases booking) { this.booking = booking; }

    @PostMapping("/me/appointments")
    @ResponseStatus(HttpStatus.CREATED)
    public Ticket book(Actor actor, @RequestHeader(value = KEY, required = false) String key, @RequestBody Book body) { return booking.book(actor, body, key); }

    @GetMapping("/me/appointments")
    public List<Ticket> mine(Actor actor) { return booking.mine(actor); }

    @GetMapping("/me/appointments/{id}")
    public Ticket ticket(Actor actor, @PathVariable("id") String id) { return booking.ticket(actor, id); }

    @GetMapping("/me/appointments/{id}/openings")
    public List<Availability> myOpenings(Actor actor, @PathVariable("id") String id, @RequestParam("from") LocalDate from, @RequestParam("to") LocalDate to) {
        return booking.openings(actor, id, from, to);
    }

    @PostMapping("/me/appointments/{id}/reschedule")
    public Ticket rescheduleMine(Actor actor, @PathVariable("id") String id, @RequestBody Reschedule body) { return booking.rescheduleMine(actor, id, body); }

    @PostMapping("/me/appointments/{id}/cancel")
    public Ticket cancelMine(Actor actor, @PathVariable("id") String id, @RequestBody ReasonBody body) { return booking.cancelMine(actor, id, body.reason()); }

    @PostMapping("/desk/appointments")
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentView bookByPhone(Actor actor, @RequestHeader(value = KEY, required = false) String key, @RequestBody Book body) {
        return booking.bookByPhone(actor, body, key);
    }

    @GetMapping("/desk/appointments")
    public Page<AppointmentView> search(Actor actor, @RequestParam(value = "from", required = false) LocalDate from, @RequestParam(value = "to", required = false) LocalDate to,
                                        @RequestParam(value = "status", required = false) AppointmentStatus status, @RequestParam(value = "q", required = false) String q,
                                        @RequestParam(value = "page", defaultValue = "0") int page, @RequestParam(value = "size", defaultValue = "50") int size) {
        return booking.search(actor, from, to, status, q, page, size);
    }

    @PostMapping("/desk/appointments/{id}/confirm")
    public AppointmentView confirm(Actor actor, @PathVariable("id") String id) { return booking.confirm(actor, id); }

    @PostMapping("/desk/appointments/{id}/reject")
    public AppointmentView reject(Actor actor, @PathVariable("id") String id, @RequestBody ReasonBody body) { return booking.reject(actor, id, body.reason()); }

    @GetMapping("/desk/appointments/{id}/openings")
    public List<Availability> openings(Actor actor, @PathVariable("id") String id, @RequestParam("from") LocalDate from, @RequestParam("to") LocalDate to) {
        return booking.openings(actor, id, from, to);
    }

    @PostMapping("/desk/appointments/{id}/reschedule")
    public AppointmentView reschedule(Actor actor, @PathVariable("id") String id, @RequestBody Reschedule body) { return booking.reschedule(actor, id, body); }

    @PostMapping("/desk/appointments/{id}/cancel")
    public AppointmentView cancel(Actor actor, @PathVariable("id") String id, @RequestBody DeskCancelBody body) {
        return booking.cancel(actor, id, body.reason(), body.byPatient());
    }

    @GetMapping("/desk/shifts/{id}/affected")
    public List<AppointmentView> affected(Actor actor, @PathVariable("id") String id) { return booking.affected(actor, id); }

    @GetMapping("/desk/calls")
    public List<CallTask> calls(Actor actor) { return booking.calls(actor); }

    @PostMapping("/desk/calls/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void finishCall(Actor actor, @PathVariable("id") String id, @RequestBody CallBody body) { booking.finishCall(actor, id, body.result(), body.note()); }
}
