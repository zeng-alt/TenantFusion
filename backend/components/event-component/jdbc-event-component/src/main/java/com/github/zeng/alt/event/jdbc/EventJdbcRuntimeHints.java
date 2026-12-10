package com.github.zeng.alt.event.jdbc;

import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

/**
 * 原生构建保留事件迁移资源和 Liquibase 动态创建的过滤器。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public class EventJdbcRuntimeHints implements RuntimeHintsRegistrar {
    @Override
    public void registerHints(RuntimeHints hints, ClassLoader classLoader) {
        hints.resources().registerPattern("db/event/*");
        hints.reflection().registerType(EventLegacyChangeLogFilter.class, MemberCategory.INVOKE_PUBLIC_CONSTRUCTORS);
    }
}
