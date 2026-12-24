package vn.songtu.clinic.application.reception.in;

import java.util.List;
import vn.songtu.clinic.application.reception.in.ReceptionViews.*;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.domain.reception.PriorityReason;

/** TD-01, 02, 04, 07, 08 và KB-01. */
public interface ReceptionUseCases {

    record CheckIn(String identityNo, String address, Double weightKg, String companionName, PriorityReason priority) { }

    /** @param allowOverbook lễ tân đã biết hết khung và vẫn muốn chèn (QT-10) */
    record WalkIn(String patientId, String serviceId, String doctorId, String reason, CheckIn details, boolean allowOverbook) { }

    // Quầy

    List<DeskLookup> lookup(Actor actor, String qr, String text);

    QueueEntry checkIn(Actor actor, String appointmentId, CheckIn details);

    QueueEntry walkIn(Actor actor, WalkIn command, String idempotencyKey);

    List<RoomQueue> queues(Actor actor);

    QueueEntry prioritise(Actor actor, String ticketId, PriorityReason reason);

    /** Khách bị bỏ qua đã quay lại. */
    QueueEntry comeBack(Actor actor, String ticketId);

    QueueEntry transfer(Actor actor, String ticketId, String shiftId);

    void leave(Actor actor, String ticketId, String reason);

    // Phòng khám

    List<QueueEntry> myQueue(Actor actor);

    QueueEntry callNext(Actor actor);

    QueueEntry callAgain(Actor actor, String ticketId);

    QueueEntry skip(Actor actor, String ticketId);

    QueueEntry start(Actor actor, String ticketId);

    /** Khách ra ngoài làm xét nghiệm; bác sĩ khám người khác được. */
    QueueEntry awaitResult(Actor actor, String ticketId);

    QueueEntry resultReady(Actor actor, String ticketId);

    // Công khai

    List<BoardRoom> board();

    /** Tác vụ nền: đóng phiếu bỏ dở (QT-12b). */
    int closeAbandoned();
}
