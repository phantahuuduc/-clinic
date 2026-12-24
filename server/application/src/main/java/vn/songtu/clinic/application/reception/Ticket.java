package vn.songtu.clinic.application.reception;

import java.time.Instant;
import java.time.LocalDate;
import vn.songtu.clinic.domain.reception.PriorityReason;
import vn.songtu.clinic.domain.reception.QueueRules.Place;
import vn.songtu.clinic.domain.reception.TicketStatus;

public record Ticket(String id, String appointmentId, String roomId, LocalDate workDate, int number, TicketStatus status, PriorityReason priorityReason,
                     Instant orderAt, int callCount, Instant calledAt, Double weightKg, String companionName) {

    public Place place() { return new Place(priorityReason != null, orderAt, number); }
}
