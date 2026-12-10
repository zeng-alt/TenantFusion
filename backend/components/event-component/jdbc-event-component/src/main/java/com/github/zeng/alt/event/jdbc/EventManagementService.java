package com.github.zeng.alt.event.jdbc;

import com.github.zeng.alt.event.context.EventContextTemplate;
import com.github.zeng.alt.api.rest.PageRestResponse;
import io.vavr.collection.HashMap;
import io.vavr.control.Either;
import io.vavr.control.Option;
import lombok.RequiredArgsConstructor;
import java.util.Map;

/**
 * 服务内查询和失败记录重试；处理工作仍交给所属框架。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
public class EventManagementService {
    private final JdbcEventRepository repository;
    private final EventRetryService retries;
    private final EventContextTemplate contexts;
    private final EventStoreProperties properties;

    public PageRestResponse<EventRecordVO> page(EventPageQuery query) {
        final var page = repository.page(query);
        return PageRestResponse.of(page.getContent(), page.getTotalElements(), page.getSize(), page.getNumber() + 1);
    }

    public Map<String, Long> countByStatus(EventPageQuery query) {
        return repository.countByStatus(query);
    }

    public Option<EventDetailVO> getDetail(EventKind kind, String id) {
        return repository.getDetail(kind, id);
    }

    public Either<String, Boolean> retry(EventKind kind, String id) {
        final var master = HashMap.ofAll(contexts.capture()).filterKeys(key -> !key.startsWith("request.routing.")
                        && !key.equals("request.database") && !key.equals("request.schema"))
                .put("request.tenantId", properties.getTenantId()).toJavaMap();
        // 在事务代理之前确定管理连接的租户；框架处理事件时另行恢复事件原来的上下文。
        try (final var scope = contexts.restore(master)) {
            return retries.retry(kind, id);
        }
    }
}
