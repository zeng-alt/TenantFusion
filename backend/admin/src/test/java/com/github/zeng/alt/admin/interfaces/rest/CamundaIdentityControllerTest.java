package com.github.zeng.alt.admin.interfaces.rest;

import com.github.zeng.alt.admin.infrastructure.repository.RoleRepository;
import com.github.zeng.alt.admin.infrastructure.repository.UserRepository;
import com.github.zeng.alt.admin.infrastructure.repository.UserRoleRepository;
import com.github.zeng.alt.security.api.PasswordLoginHandler;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.core.SecurityAutoConfiguration;
import com.github.zeng.alt.security.core.web.config.WebSecurityAutoConfiguration;
import com.github.zeng.alt.storage.StorageTemplate;
import com.github.zeng.alt.storage.redisson.suepr.RedissonStringOperations;
import com.github.zeng.alt.tenant.api.TenantMetadataProvider;
import io.vavr.control.Option;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.redisson.Redisson;
import org.redisson.config.Config;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetailsService;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 验证流程身份接口与管理端共用密码登录策略。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class CamundaIdentityControllerTest {
    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(SecurityAutoConfiguration.class, WebSecurityAutoConfiguration.class))
            .withPropertyValues("security.username-login.lockout.max-failures=2")
            .withBean(ObjectMapper.class, () -> JsonMapper.builder().build())
            .withBean(UserDetailsService.class, () -> name -> SecurityUser.withUsername(name)
                    .tenant("master").id("42").password("{noop}right").roles().build())
            .withBean(UserRepository.class, () -> mock(UserRepository.class))
            .withBean(RoleRepository.class, () -> mock(RoleRepository.class))
            .withBean(UserRoleRepository.class, () -> mock(UserRoleRepository.class))
            .withBean(TenantMetadataProvider.class, () -> mock(TenantMetadataProvider.class))
            .withBean(CamundaIdentityController.class);

    @Test
    void workflowSuccessClearsFailuresAndWorkflowRejectionsKeepTheBooleanContract() {
        runner.run(context -> {
            final var workflow = context.getBean(CamundaIdentityController.class);
            final var manager = context.getBean(AuthenticationManager.class);
            final var wrong = UsernamePasswordAuthenticationToken.unauthenticated("alice", "wrong");
            assertThatThrownBy(() -> manager.authenticate(wrong)).isInstanceOf(BadCredentialsException.class);
            assertThat(validate(workflow, "right")).isTrue();
            assertThatThrownBy(() -> manager.authenticate(wrong)).isInstanceOf(BadCredentialsException.class);
            assertThat(validate(workflow, "wrong")).isFalse();
            assertThat(validate(workflow, "right")).isFalse();
            assertThatThrownBy(() -> manager.authenticate(wrong)).isInstanceOf(LockedException.class);
        });
    }

    @Test
    void returnsFalseForCustomRejectionsButPropagatesServiceErrors() {
        runner.withBean(PasswordLoginHandler.class, () -> account ->
                Option.of(new InsufficientAuthenticationException("需要额外验证"))
        ).run(context -> assertThat(validate(context.getBean(CamundaIdentityController.class), "right")).isFalse());
        runner.withBean(PasswordLoginHandler.class, () -> account ->
                Option.of(new AuthenticationServiceException("身份服务不可用"))
        ).run(context -> assertThatThrownBy(() -> validate(context.getBean(CamundaIdentityController.class), "right"))
                .isInstanceOf(AuthenticationServiceException.class));
    }

    @Test
    @Tag("docker")
    @EnabledIfEnvironmentVariable(named = "SECURITY_TEST_REDIS_PORT", matches = "[0-9]+")
    void redisUnlocksAutomaticallyAndStartsAFreshStreak() {
        final var config = new Config();
        config.useSingleServer().setAddress("redis://127.0.0.1:" + System.getenv("SECURITY_TEST_REDIS_PORT"));
        final var redis = Redisson.create(config);
        try {
            final var storage = mock(StorageTemplate.class);
            when(storage.opsForString()).thenReturn(new RedissonStringOperations(redis));
            runner.withBean(StorageTemplate.class, () -> storage)
                    .withPropertyValues("security.username-login.lockout.duration=1s")
                    .run(context -> {
                        final var workflow = context.getBean(CamundaIdentityController.class);
                        assertThat(validate(workflow, "wrong")).isFalse();
                        assertThat(validate(workflow, "wrong")).isFalse();
                        assertThat(validate(workflow, "right")).isFalse();
                        await().atMost(Duration.ofSeconds(5)).until(() -> validate(workflow, "right"));
                        assertThat(validate(workflow, "wrong")).isFalse();
                        assertThat(validate(workflow, "right")).isTrue();
                    });
        } finally {
            redis.shutdown();
        }
    }

    private boolean validate(CamundaIdentityController workflow, String password) {
        final var request = new CamundaIdentityController.PasswordCheckRequest();
        request.setPassword(password);
        return workflow.validatePassword("alice", request);
    }
}
