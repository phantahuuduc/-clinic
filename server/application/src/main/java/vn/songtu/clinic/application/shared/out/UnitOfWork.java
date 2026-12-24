package vn.songtu.clinic.application.shared.out;

import java.util.function.Supplier;

/** Ranh giới giao dịch. Gọi lồng nhau thì dùng chung giao dịch ngoài cùng (ADR-0003). */
public interface UnitOfWork {

    <T> T call(Supplier<T> work);

    default void run(Runnable work) {
        call(() -> { work.run(); return null; });
    }
}
