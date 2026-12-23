package com.github.zeng.alt.workflow.service.impl;

import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.stream.Stream;

/**
 * 用户工作台的身份只从认证和租户上下文解析。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
final class WorkflowIdentity {
    private WorkflowIdentity() {
    }

    static String tenant() {
        final String tenant = TenantContextHolder.getTenantId();
        if (!StringUtils.hasText(tenant)) {
            throw new BaseException("请先选择租户");
        }
        return tenant;
    }

    static String user() {
        final var account = UserContextHolder.getSecurityUser();
        if (account == null || !tenant().equals(account.getTenant()) || !StringUtils.hasText(account.getUsername())) {
            throw new BaseException("请使用当前租户的账号办理流程");
        }
        return account.getUsername();
    }

    static List<String> groups() {
        final var account = UserContextHolder.getSecurityUser();
        return Stream.concat(account.selectedRoleCodes().stream(),
                Stream.ofNullable(account.getIdentityDepartmentId()).map(id -> "dept:" + id)).distinct().toList();
    }
}
