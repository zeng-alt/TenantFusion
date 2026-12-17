package com.github.zeng.alt.admin.infrastructure.listener;

import com.github.zeng.alt.admin.domain.event.DataPermissionRulesChangedEvent;
import com.github.zeng.alt.security.data.cache.DataPermissionCache;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 在规则写入提交后失效受影响的 DATA 缓存。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Component
@RequiredArgsConstructor
public class DataPermissionRulesChangedListener {
    private final DataPermissionCache cache;

    /** 复用缓存组件的提交后回调，在当前写入事务内登记失效。 */
    @EventListener
    public void invalidate(DataPermissionRulesChangedEvent event) {
        event.targets().forEach(target ->
                cache.invalidateRule(event.tenant(), target.serviceId(), target.resource(), target.roleCode()));
    }
}
