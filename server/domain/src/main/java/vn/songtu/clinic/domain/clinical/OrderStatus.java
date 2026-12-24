package vn.songtu.clinic.domain.clinical;

/** RESULT_LATER: đã làm, kết quả gửi sau, vẫn tính tiền. NOT_DONE: không làm, không tính tiền. */
public enum OrderStatus {

    ORDERED, DONE, RESULT_LATER, NOT_DONE;

    public boolean isPerformed() { return this == DONE || this == RESULT_LATER; }
}
