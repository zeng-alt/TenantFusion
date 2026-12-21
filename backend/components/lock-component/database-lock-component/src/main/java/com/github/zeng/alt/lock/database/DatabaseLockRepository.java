package com.github.zeng.alt.lock.database;

import com.github.zeng.alt.lock.exception.LockException;
import com.github.zeng.alt.lock.model.LockInfo;
import com.github.zeng.alt.lock.model.LockUtils;
import io.vavr.Lazy;
import io.vavr.control.Option;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.sql.Types;
import java.util.concurrent.TimeUnit;

/**
 * 以锁名为主键、每次获取的唯一标识为持有者。租约由数据库在每次尝试时计算。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
final class DatabaseLockRepository {

    private static final String POSTGRES = """
            INSERT INTO sys_distributed_lock AS l (lock_name, instance_id, locked_at, expire_at)
            VALUES (?, ?, statement_timestamp(), statement_timestamp() + CAST(? AS bigint) * INTERVAL '1 millisecond')
            ON CONFLICT (lock_name) DO UPDATE
            SET instance_id = EXCLUDED.instance_id, locked_at = EXCLUDED.locked_at, expire_at = EXCLUDED.expire_at
            WHERE l.expire_at IS NOT NULL AND l.expire_at <= EXCLUDED.locked_at
            """;
    private static final String H2 = """
            MERGE INTO sys_distributed_lock l
            USING (VALUES (CAST(? AS VARCHAR), CAST(? AS VARCHAR), CAST(? AS BIGINT))) s(k, v, ms)
            ON l.lock_name = s.k
            WHEN MATCHED AND l.expire_at IS NOT NULL AND l.expire_at <= CURRENT_TIMESTAMP THEN
                UPDATE SET instance_id = s.v, locked_at = CURRENT_TIMESTAMP,
                    expire_at = DATEADD(MILLISECOND, s.ms, CURRENT_TIMESTAMP)
            WHEN NOT MATCHED THEN
                INSERT (lock_name, instance_id, locked_at, expire_at)
                VALUES (s.k, s.v, CURRENT_TIMESTAMP, DATEADD(MILLISECOND, s.ms, CURRENT_TIMESTAMP))
            """;

    private final JdbcClient jdbc;
    private final Lazy<Boolean> postgres;

    DatabaseLockRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
        this.postgres = Lazy.of(() -> switch (jdbc.sql("SELECT 1")
                .query((rs, row) -> rs.getStatement().getConnection().getMetaData().getDatabaseProductName()).single()) {
            case "PostgreSQL" -> true;
            case "H2" -> false;
            default -> throw new LockException("数据库锁只支持 PostgreSQL 和 H2");
        });
    }

    /** 超时为零也尝试一次。每次重试传递完整租期，等待时间不占用租期。 */
    Option<LockInfo> acquire(String key, long leaseMillis, long waitMillis) {
        final String owner = LockUtils.simpleUUID();
        final long waitNanos = TimeUnit.MILLISECONDS.toNanos(waitMillis);
        final long start = System.nanoTime();
        int attempts = 0;
        do {
            attempts++;
            if (tryAcquire(key, owner, leaseMillis)) {
                return Option.some(new LockInfo(key, owner, leaseMillis, waitMillis, attempts, owner, null));
            }
            final long remaining = waitNanos - (System.nanoTime() - start);
            if (remaining <= 0) {
                break;
            }
            try {
                TimeUnit.NANOSECONDS.sleep(Math.min(remaining, TimeUnit.MILLISECONDS.toNanos(50)));
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return Option.none();
            }
        } while (System.nanoTime() - start < waitNanos);
        return Option.none();
    }

    private boolean tryAcquire(String key, String owner, long leaseMillis) {
        final boolean pg = postgres.get();
        final var sql = jdbc.sql(pg ? POSTGRES : H2)
                .param(key)
                .param(owner)
                .param(3, leaseMillis > 0 ? leaseMillis : null, Types.BIGINT);
        if (pg) {
            return sql.update() == 1;
        }
        try {
            return sql.update() == 1;
        } catch (DuplicateKeyException concurrentInsert) {
            // H2 允许两个 MERGE 同时进入 NOT MATCHED，主键只允许一个插入成功。
            return false;
        }
    }

    boolean release(String key, String owner) {
        return jdbc.sql("DELETE FROM sys_distributed_lock WHERE lock_name = ? AND instance_id = ?")
                .params(key, owner).update() == 1;
    }

    boolean isLocked(String key, Option<String> owner) {
        final String now = postgres.get() ? "statement_timestamp()" : "CURRENT_TIMESTAMP";
        final var query = jdbc.sql("SELECT COUNT(*) FROM sys_distributed_lock WHERE lock_name = ?"
                + " AND (expire_at IS NULL OR expire_at > " + now + ")"
                + (owner.isDefined() ? " AND instance_id = ?" : "")).param(key);
        owner.peek(query::param);
        return query.query(Long.class).single() > 0;
    }
}
