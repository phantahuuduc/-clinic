package vn.songtu.clinic.persistence;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.songtu.clinic.application.shared.out.UnitOfWork;

public final class JdbcUnitOfWork implements UnitOfWork {

    private static final int RETRIES = 3;

    private final TransactionTemplate tx;

    public JdbcUnitOfWork(PlatformTransactionManager manager) {
        tx = new TransactionTemplate(manager);
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    @Override
    public <T> T call(Supplier<T> work) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) return work.get();
        for (int attempt = 0; ; attempt++) {
            try {
                return tx.execute(status -> work.get());
            } catch (PessimisticLockingFailureException deadlock) {
                if (attempt == RETRIES) throw deadlock;
                pause(attempt);
            }
        }
    }

    /** Nghỉ ngẫu nhiên để các giao dịch vừa khóa chéo không đâm vào nhau lần nữa. */
    private static void pause(int attempt) {
        try {
            Thread.sleep(ThreadLocalRandom.current().nextLong(5, 40L << attempt));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
