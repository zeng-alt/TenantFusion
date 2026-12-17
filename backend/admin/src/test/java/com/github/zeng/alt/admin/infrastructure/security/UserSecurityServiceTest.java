package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.security.api.LoginHelper;
import com.github.zeng.alt.security.rbac.serve.repository.RbacResourceService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.Mockito.mock;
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
        service.update(7L, true);

        verify(rbac).removeUserRole(List.of("7"));
        verify(login).logout("7");
    }

    @Test
    void shouldKeepActiveUserSessionsWhenInvalidatingRoles() {
        service.update(7L, false);

        verify(rbac).removeUserRole(List.of("7"));
        verifyNoInteractions(login);
    }
}
