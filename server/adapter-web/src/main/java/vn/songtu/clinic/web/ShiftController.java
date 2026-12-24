package vn.songtu.clinic.web;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.songtu.clinic.application.schedule.in.ScheduleUseCases;
import vn.songtu.clinic.application.schedule.in.ScheduleUseCases.*;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.domain.schedule.ShiftPlan;

/** Ca trực dùng chung cho chủ phòng khám, lễ tân và bác sĩ; ca sử dụng quyết định ai làm được gì. */
@RestController
@RequestMapping("/api/v1/staff/shifts")
public class ShiftController {

    record CancelBody(Instant from, String reason) { }
    record DelayBody(int minutes) { }

    private final ScheduleUseCases schedule;

    public ShiftController(ScheduleUseCases schedule) { this.schedule = schedule; }

    @GetMapping
    public List<ShiftView> list(Actor actor, @RequestParam("from") LocalDate from, @RequestParam("to") LocalDate to,
                                @RequestParam(value = "doctor", required = false) String doctor) {
        return schedule.list(actor, from, to, doctor);
    }

    @PostMapping("/preview")
    public List<PlannedDay> preview(Actor actor, @RequestBody ShiftPlan plan) { return schedule.preview(actor, plan); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public List<String> create(Actor actor, @RequestBody CreateShifts body) { return schedule.create(actor, body); }

    @PostMapping("/{id}/publish")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void publish(Actor actor, @PathVariable("id") String id) { schedule.publish(actor, id); }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void discard(Actor actor, @PathVariable("id") String id) { schedule.discard(actor, id); }

    @PostMapping("/{id}/cancel")
    public CancelResult cancel(Actor actor, @PathVariable("id") String id, @RequestBody CancelBody body) {
        return schedule.cancel(actor, id, body.from(), body.reason());
    }

    @PostMapping("/{id}/close")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void close(Actor actor, @PathVariable("id") String id) { schedule.close(actor, id); }

    @PostMapping("/{id}/delay")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delay(Actor actor, @PathVariable("id") String id, @RequestBody DelayBody body) { schedule.delay(actor, id, body.minutes()); }
}
