package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.domain.command.PatchUserCmd;
import com.github.zeng.alt.admin.domain.command.handler.UserCommandHandler;
import com.github.zeng.alt.admin.domain.command.handler.UserRoleCommandHandler;
import com.github.zeng.alt.admin.domain.model.aggregate.UserAccount;
import com.github.zeng.alt.admin.domain.port.repository.UserAccountRepository;
import com.github.zeng.alt.admin.domain.port.security.UserAccountSecurity;
import com.github.zeng.alt.admin.domain.port.security.UserResourceResolver;
import com.github.zeng.alt.admin.infrastructure.entity.User;
import com.github.zeng.alt.admin.infrastructure.repository.UserRepository;
import com.github.zeng.alt.security.abac.AbacPolicy;
import com.github.zeng.alt.security.abac.AbacTemplate;
import com.github.zeng.alt.security.abac.core.AbacProperties;
import com.github.zeng.alt.security.abac.core.AbacTemplateImpl;
import com.github.zeng.alt.security.abac.method.AbacAuthorizeAttributeRegistry;
import com.github.zeng.alt.security.abac.method.AbacEnvironmentProvider;
import com.github.zeng.alt.security.abac.method.AbacMethodAdvisor;
import com.github.zeng.alt.security.abac.method.AbacMethodInterceptor;
import com.github.zeng.alt.security.abac.method.AbacSubject;
import com.github.zeng.alt.security.abac.method.AbacSubjectProvider;
import com.github.zeng.alt.security.abac.spel.SpelAbacEvaluator;
import com.github.zeng.alt.security.api.AuthHelper;
import io.vavr.control.Either;
import io.vavr.control.Option;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 注解驱动授权闭环：@AbacAuthorize 声明 UserResourceResolver，经 AOP 代理在任何变更前完成属性授权。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@ExtendWith(MockitoExtension.class)
class UserAbacAuthorizationTest {
    private static final PatchUserCmd PATCH = new PatchUserCmd(Option.some("updated"), Option.none(), Option.some(10L),
            Option.some(List.of(12L)));
    @Mock private UserAccountRepository users;
    @Mock private UserRoleCommandHandler roles;
    @Mock private UserAccountSecurity security;
    @Mock private PasswordEncoder passwords;
    @Mock private AuthHelper auth;
    @InjectMocks private UserCommandHandler commands;

    @Test
    void shouldRejectBeforeMutatingUserRolesOrCaches() {
        final var proxy = proxied(10L, 20L);
        assertThatThrownBy(() -> proxy.patchUser(42L, PATCH))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(users, roles, security);
    }

    @Test
    void shouldUpdateAfterAuthorization() {
        final var user = new UserAccount(Option.some(42L),
                new UserAccount.Details(Option.some("before"), Option.some(true), Option.none()), Option.none(),
                new UserAccount.Profile(Option.none(), Option.none(), Option.none()));
        when(users.findById(42L)).thenReturn(Option.of(user));
        when(users.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        final var proxy = proxied(10L, 10L);

        assertThat(proxy.patchUser(42L, PATCH).get()).isEqualTo(42L);
        verify(users).save(user.changeDetails(new UserAccount.Details(PATCH.username(), PATCH.enabled(), PATCH.deptId())));
        verify(roles).replaceRoles(42L, Set.of(12L));
        verify(security).revokeSessions(List.of(42L));
    }

    private UserCommandHandler proxied(long subjectDeptId, long resourceDeptId) {
        final AbacSubjectProvider subjectProvider = permission ->
                Either.right(new AbacSubject("t001", Map.of("deptId", subjectDeptId), java.util.Map.of("authenticated", true)));
        final AbacEnvironmentProvider environmentProvider = context -> Map.of();
        final UserRepository resourceUsers = mock(UserRepository.class);
        final User resourceUser = new User();
        resourceUser.setUserId(42L);
        resourceUser.setDeptId(resourceDeptId);
        resourceUser.setTenantBy("t001");
        when(resourceUsers.findById(42L)).thenReturn(Option.of(resourceUser));
        final UserResourceResolver resolver =
                new JpaUserResourceResolver(resourceUsers, Mappers.getMapper(AbacUserMapper.class));
        final StaticListableBeanFactory beans = new StaticListableBeanFactory();
        beans.addBean("userResourceResolver", resolver);
        final AbacTemplate template = new AbacTemplateImpl(
                context -> List.of(new AbacPolicy("1",
                "t001",
                "user:update",
                "#id == #p0 and #dto.username == 'updated' and #dto.roleIds[0] == 12"
                        + " and #dto.deptId == 10 and resource.id == #id and principal.deptId == resource.deptId",
                true)),
                new SpelAbacEvaluator(), new AbacProperties());
        final AbacMethodInterceptor interceptor = new AbacMethodInterceptor(
                new AbacAuthorizeAttributeRegistry(), subjectProvider, environmentProvider, beans, template);
        final ProxyFactory factory = new ProxyFactory(commands);
        factory.setProxyTargetClass(true);
        factory.addAdvisor(new AbacMethodAdvisor(interceptor, 0));
        return (UserCommandHandler) factory.getProxy();
    }
}
