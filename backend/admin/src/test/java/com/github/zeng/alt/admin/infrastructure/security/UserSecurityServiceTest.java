package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.security.api.LoginHelper;
import com.github.zeng.alt.security.rbac.serve.repository.RbacResourceService;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionSynchronizationUtils;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * 验证停用用户会撤销全部会话，普通资料更新保留会话。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class UserSecurityServiceTest {
    private final RbacResourceService rbac = mock(RbacResourceService.class);
    private final LoginHelper login = mock(LoginHelper.class);
    private final UserSecurityService service = new UserSecurityService(rbac, login);

    @Test
    void shouldInvalidateRolesAndRevokeDisabledUserSessions() {
        service.revokeSessions(List.of(7L));

        verify(rbac).removeUserRole(List.of("7"));
        verify(login).logout("7");
    }

    @Test
    void invalidatesIdentityOnlyAfterCommitAndKeepsRefreshCredentials() {
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.invalidateIdentity(List.of(7L, 7L));
            verifyNoInteractions(rbac, login);
            TransactionSynchronizationUtils.triggerAfterCommit();
            verify(login).invalidateIdentity("7");
            verify(login, never()).logout("7");
            verify(rbac).removeUserRole(List.of("7"));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void doesNotEvictOrRevokeOnRollback() {
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.revokeSessions(List.of(7L));
            service.invalidateIdentity(List.of(8L));
            TransactionSynchronizationUtils.triggerAfterCompletion(
                    org.springframework.transaction.support.TransactionSynchronization.STATUS_ROLLED_BACK);
            verifyNoInteractions(rbac, login);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void revokesOnlyDistinctAffectedAccounts() {
        service.revokeSessions(List.of());
        verifyNoInteractions(login, rbac);
        service.revokeSessions(List.of(7L, 8L, 7L));
        verify(login).logout("7");
        verify(login).logout("8");
        verify(rbac).removeUserRole(List.of("7", "8"));
    }
}
