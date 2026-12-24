package vn.songtu.clinic.application.shared.out;

/** Số tăng dần không nhảy cóc, vì tăng trong cùng giao dịch với bản ghi dùng nó. */
public interface Counters {

    long next(String name);
}
