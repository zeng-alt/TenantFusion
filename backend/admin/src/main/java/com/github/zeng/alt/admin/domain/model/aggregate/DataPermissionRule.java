package com.github.zeng.alt.admin.domain.model.aggregate;

import com.github.zeng.alt.admin.domain.model.value.DataPermissionRuleScope;
import com.github.zeng.alt.admin.domain.model.value.DataPermissionRuleTarget;
import io.vavr.control.Option;

/**
 * 当前租户内的数据权限规则聚合根，维护查询目标、数据范围和启用状态。
 *
 * @param id 规则标识，新规则入库前为空
 * @param tenant 所属租户
 * @param target 数据资源和角色
 * @param scope 数据范围
 * @param enabled 是否启用
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record DataPermissionRule(
    Option<Long> id,
    String tenant,
    DataPermissionRuleTarget target,
    DataPermissionRuleScope scope,
    boolean enabled
) {
    /** 创建尚未分配存储标识的规则。 */
    public static DataPermissionRule create(
            String tenant, DataPermissionRuleTarget target, DataPermissionRuleScope scope, boolean enabled
    ) {
        return new DataPermissionRule(Option.none(), tenant, target, scope, enabled);
    }

    /** 替换规则的配置，沿用原标识和所属租户。 */
    public DataPermissionRule change(DataPermissionRuleTarget target, DataPermissionRuleScope scope, boolean enabled) {
        return new DataPermissionRule(id, tenant, target, scope, enabled);
    }
}
