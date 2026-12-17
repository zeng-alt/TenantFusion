package com.github.zeng.alt.event.jdbc;

import io.namastack.outbox.OutboxProcessingScheduler;
import io.namastack.outbox.instance.OutboxInstanceRegistry;
import liquibase.change.core.SQLFileChange;
import liquibase.precondition.core.TableExistsPrecondition;
import org.springframework.aot.hint.ExecutableMode;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

import java.util.List;

/**
 * 原生构建保留事件迁移资源、Liquibase 反射绑定和 Outbox 调度入口。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public class EventJdbcRuntimeHints implements RuntimeHintsRegistrar {
    @Override
    public void registerHints(RuntimeHints hints, ClassLoader classLoader) {
        hints.resources().registerPattern("db/event/*");
        hints.reflection().registerType(EventLegacyChangeLogFilter.class, MemberCategory.INVOKE_PUBLIC_CONSTRUCTORS);
        hints.reflection().registerType(SQLFileChange.class, MemberCategory.INVOKE_PUBLIC_METHODS);
        hints.reflection().registerType(TableExistsPrecondition.class, MemberCategory.INVOKE_PUBLIC_METHODS);
        // Namastack 手动创建 ScheduledMethodRunnable，Spring AOT 无法通过 @Scheduled 发现这两个入口。
        hints.reflection().registerType(OutboxProcessingScheduler.class,
                type -> type.withMethod("process", List.of(), ExecutableMode.INVOKE));
        hints.reflection().registerType(OutboxInstanceRegistry.class,
                type -> type.withMethod("performHeartbeatAndCleanup", List.of(), ExecutableMode.INVOKE));
    }
}
