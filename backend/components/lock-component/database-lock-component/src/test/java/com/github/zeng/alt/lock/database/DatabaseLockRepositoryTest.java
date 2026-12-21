package com.github.zeng.alt.lock.database;

import com.github.zeng.alt.lock.model.LockInfo;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Maybe;
import io.reactivex.rxjava3.schedulers.Schedulers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * DatabaseLockRepository 行为回归测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class DatabaseLockRepositoryTest {
    @Test
    void concurrentInsertsAndTakeoversHaveOneOwner() {
        final var source = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        new ResourceDatabasePopulator(new ClassPathResource("schema.sql")).execute(source);
        verifyOwnership(source);
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "LOCK_TEST_POSTGRES_URL", matches = ".+")
    void postgresContentionKeepsTransactionUsable() {
        final var source = new DriverManagerDataSource(
                System.getenv("LOCK_TEST_POSTGRES_URL"),
                System.getenv("LOCK_TEST_POSTGRES_USER"),
                System.getenv("LOCK_TEST_POSTGRES_PASSWORD")
        );
        new ResourceDatabasePopulator(new ClassPathResource("schema.sql")).execute(source);
        verifyOwnership(source);
        final var locks = new DatabaseLockTemplate(JdbcClient.create(source));
        final String key = UUID.randomUUID().toString();
        locks.lock(key);
        try {
            new TransactionTemplate(new DataSourceTransactionManager(source)).executeWithoutResult(status -> {
                assertThat(locks.tryLock(key)).isFalse();
                assertThat(locks.isLocked(key)).isTrue();
            });
        } finally {
            locks.unlock(key);
        }
    }

    private void verifyOwnership(DataSource source) {
        final JdbcClient jdbc = JdbcClient.create(source);
        final var locks = new DatabaseLockTemplate(jdbc);
        final String key = UUID.randomUUID().toString();
        final LockInfo first = compete(locks, key);
        jdbc.sql("UPDATE sys_distributed_lock SET expire_at = TIMESTAMP '2000-01-01 00:00:00' WHERE lock_name = ?")
                .param(key).update();
        final LockInfo successor = compete(locks, key);
        assertThat(locks.releaseLock(first)).isFalse();
        assertThat(locks.isLocked(key)).isTrue();
        assertThat(locks.releaseLock(successor)).isTrue();
    }

    private LockInfo compete(DatabaseLockTemplate locks, String key) {
        final var start = new CyclicBarrier(2);
        final var winners = Flowable.range(0, 2)
                .flatMapMaybe(index -> Maybe.fromCallable(() -> {
                    start.await(5, TimeUnit.SECONDS);
                    return locks.lock(key, 60000, 0);
                }).subscribeOn(Schedulers.io()))
                .toList().blockingGet();
        assertThat(winners).hasSize(1);
        return winners.getFirst();
    }
}
