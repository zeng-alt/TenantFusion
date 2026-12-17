package com.github.zeng.alt.admin.domain.port.security;

import com.github.zeng.alt.admin.domain.model.value.DataPermissionRuleTarget;
import io.vavr.control.Option;

/**
 * 为启用的 DATA 规则解析角色，并在同一事务内维护角色的基础授权。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface DataPermissionRuleGrantService {
    Option<Long> findEnabledRoleId(String tenant, String roleCode);

    void grant(String tenant, DataPermissionRuleTarget target, Long roleId);
}
