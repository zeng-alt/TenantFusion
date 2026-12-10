package com.github.zeng.alt.event.jdbc;

import liquibase.changelog.IncludeAllFilter;
import java.util.Set;

/**
 * 新的服务级迁移接管旧事件 DDL，避免租户迁移继续创建事件表。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public class EventLegacyChangeLogFilter implements IncludeAllFilter {
    private static final Set<String> LEGACY_FILES = Set.of(
            "V0001-2026-04-09-init-event-publication.sql",
            "V0023-2026-11-12-modulith-event-lifecycle.sql",
            "V0024-2026-11-13-namastack-outbox.sql");

    @Override
    public boolean include(String path) {
        return LEGACY_FILES.stream().noneMatch(path::endsWith);
    }
}
