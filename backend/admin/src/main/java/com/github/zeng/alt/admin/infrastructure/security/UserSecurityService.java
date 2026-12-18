package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.domain.port.security.UserAccountSecurity;
import com.github.zeng.alt.security.api.LoginHelper;
import com.github.zeng.alt.security.cache.TransactionHelper;
import com.github.zeng.alt.security.rbac.serve.repository.RbacResourceService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.function.Consumer;

/**
 * 身份变更提交后清理当前租户下受影响用户的凭证和角色缓存。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class UserSecurityService implements UserAccountSecurity {
    private final RbacResourceService rbacResourceService;
    private final LoginHelper loginHelper;

    @Override
    public void invalidateIdentity(List<Long> userIds) {
        invalidateAfterCommit(userIds, loginHelper::invalidateIdentity);
    }

    @Override
    public void revokeSessions(List<Long> userIds) {
        invalidateAfterCommit(userIds, loginHelper::logout);
    }

    private void invalidateAfterCommit(List<Long> userIds, Consumer<String> invalidate) {
        if (userIds.isEmpty()) {
            return;
        }
        final var ids = userIds.stream().distinct().map(String::valueOf).toList();
        TransactionHelper.afterCommit(() -> {
            ids.forEach(invalidate);
            rbacResourceService.removeUserRole(ids);
        });
    }
}
