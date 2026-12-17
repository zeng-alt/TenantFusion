package com.github.zeng.alt.admin.domain.event;

import com.github.zeng.alt.admin.domain.model.value.DataPermissionRuleTarget;

import java.util.Set;

/**
 * 数据权限规则变更，包含修改前后受影响的权限和角色。
 *
 * @param tenant 规则所属租户
 * @param targets 受影响的权限和角色
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record DataPermissionRulesChangedEvent(String tenant, Set<DataPermissionRuleTarget> targets) {
    public DataPermissionRulesChangedEvent {
        targets = Set.copyOf(targets);
    }
}
