package vn.songtu.clinic.domain.reception;

/** Phiếu trong hàng đợi. Số thứ tự chỉ là nhãn gọi; thứ tự nằm ở {@link QueueRules}. */
public enum TicketStatus { WAITING, CALLED, IN_ROOM, WAITING_RESULT, SKIPPED, DONE, CANCELLED }
