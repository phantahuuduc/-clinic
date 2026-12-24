package vn.songtu.clinic.web;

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
import vn.songtu.clinic.application.reception.in.ReceptionUseCases;
import vn.songtu.clinic.application.reception.in.ReceptionUseCases.CheckIn;
import vn.songtu.clinic.application.reception.in.ReceptionUseCases.WalkIn;
import vn.songtu.clinic.application.reception.in.ReceptionViews.*;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.domain.reception.PriorityReason;

@RestController
@RequestMapping("/api/v1")
public class ReceptionController {

    record PriorityBody(PriorityReason reason) { }
    record TransferBody(String shiftId) { }
    record LeaveBody(String reason) { }

    private final ReceptionUseCases reception;

    public ReceptionController(ReceptionUseCases reception) { this.reception = reception; }

    @GetMapping("/board")
    public List<BoardRoom> board() { return reception.board(); }

    @GetMapping("/desk/lookup")
    public List<DeskLookup> lookup(Actor actor, @RequestParam(value = "qr", required = false) String qr, @RequestParam(value = "q", required = false) String q) {
        return reception.lookup(actor, qr, q);
    }

    @PostMapping("/desk/appointments/{id}/check-in")
    public QueueEntry checkIn(Actor actor, @PathVariable("id") String id, @RequestBody CheckIn body) { return reception.checkIn(actor, id, body); }

    @PostMapping("/desk/walk-ins")
    @ResponseStatus(HttpStatus.CREATED)
    public QueueEntry walkIn(Actor actor, @RequestHeader(value = BookingController.KEY, required = false) String key, @RequestBody WalkIn body) {
        return reception.walkIn(actor, body, key);
    }

    @GetMapping("/desk/queue")
    public List<RoomQueue> queues(Actor actor) { return reception.queues(actor); }

    @PostMapping("/desk/tickets/{id}/priority")
    public QueueEntry prioritise(Actor actor, @PathVariable("id") String id, @RequestBody PriorityBody body) { return reception.prioritise(actor, id, body.reason()); }

    @PostMapping("/desk/tickets/{id}/return")
    public QueueEntry comeBack(Actor actor, @PathVariable("id") String id) { return reception.comeBack(actor, id); }

    @PostMapping("/desk/tickets/{id}/result-ready")
    public QueueEntry deskResultReady(Actor actor, @PathVariable("id") String id) { return reception.resultReady(actor, id); }

    @PostMapping("/desk/tickets/{id}/transfer")
    public QueueEntry transfer(Actor actor, @PathVariable("id") String id, @RequestBody TransferBody body) { return reception.transfer(actor, id, body.shiftId()); }

    @PostMapping("/desk/tickets/{id}/leave")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leave(Actor actor, @PathVariable("id") String id, @RequestBody LeaveBody body) { reception.leave(actor, id, body.reason()); }

    @GetMapping("/doctor/queue")
    public List<QueueEntry> myQueue(Actor actor) { return reception.myQueue(actor); }

    @PostMapping("/doctor/queue/call-next")
    public QueueEntry callNext(Actor actor) { return reception.callNext(actor); }

    @PostMapping("/doctor/tickets/{id}/recall")
    public QueueEntry callAgain(Actor actor, @PathVariable("id") String id) { return reception.callAgain(actor, id); }

    @PostMapping("/doctor/tickets/{id}/skip")
    public QueueEntry skip(Actor actor, @PathVariable("id") String id) { return reception.skip(actor, id); }

    @PostMapping("/doctor/tickets/{id}/start")
    public QueueEntry start(Actor actor, @PathVariable("id") String id) { return reception.start(actor, id); }

    @PostMapping("/doctor/tickets/{id}/await-result")
    public QueueEntry awaitResult(Actor actor, @PathVariable("id") String id) { return reception.awaitResult(actor, id); }

    @PostMapping("/doctor/tickets/{id}/result-ready")
    public QueueEntry resultReady(Actor actor, @PathVariable("id") String id) { return reception.resultReady(actor, id); }
}
