package com.github.zeng.alt.security.core.web.config;

import com.github.zeng.alt.security.api.PasswordLoginHandler;
import com.github.zeng.alt.security.api.PasswordLoginQuery;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.core.SecurityAutoConfiguration;
import com.github.zeng.alt.storage.GuavaCacheStringOperations;
import com.github.zeng.alt.storage.StorageTemplate;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Option;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.AccountExpiredException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 通过 Servlet 宿主实际注入的认证管理器验证密码登录策略。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class PasswordLoginTest {

    private final TestCache cache = new TestCache();
    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(SecurityAutoConfiguration.class, WebSecurityAutoConfiguration.class))
            .withBean(ObjectMapper.class, () -> JsonMapper.builder().build())
            .withBean(StorageTemplate.class, () -> {
                final var storage = mock(StorageTemplate.class);
                when(storage.opsForString()).thenReturn(cache);
                return storage;
            })
            .withBean(UserDetailsService.class, () -> username -> {
                if ("missing".equals(username)) {
                    throw new UsernameNotFoundException(username);
                }
                if ("plain".equals(username)) {
                    return User.withUsername(username).password("{noop}right").roles().build();
                }
                final String tenant = TenantContextHolder.getTenantId();
                return SecurityUser.withUsername(username).password("{noop}right").id("7")
                        .tenant(tenant == null ? "master" : tenant).disabled("disabled".equals(username))
                        .accountExpired("expired".equals(username)).accountLocked("locked".equals(username))
                        .roles().build();
            });

    @AfterEach
    void clearTenant() {
        TenantContextHolder.clear();
    }

    @Test
    void fifthFailureLocksForFifteenMinutesWithoutExtendingOnRetry() {
        runner.run(context -> {
            final var manager = context.getBean(AuthenticationManager.class);
            IntStream.range(0, 4).forEach(i -> wrongPassword(manager));
            assertThatThrownBy(() -> login(manager, "alice", "wrong")).isInstanceOf(LockedException.class);
            assertThat(cache.duration).isEqualTo(Duration.ofMinutes(15));
            assertThatThrownBy(() -> login(manager, "alice", "right")).isInstanceOf(LockedException.class);
            assertThatThrownBy(() -> login(manager, "alice", "wrong")).isInstanceOf(LockedException.class);
            assertThat(cache.locks).isOne();
            cache.delete(cache.lockKey);
            wrongPassword(manager);
            login(manager, "alice", "right");
        });
    }

    @Test
    void clearsOnSuccessAndIsolatesAccountsAndTenants() {
        runner.withPropertyValues("security.username-login.lockout.max-failures=2",
                "security.username-login.lockout.duration=45s").run(context -> {
            final var manager = context.getBean(AuthenticationManager.class);
            wrongPassword(manager);
            login(manager, "alice", "right");
            wrongPassword(manager);
            assertThatThrownBy(() -> login(manager, "alice", "wrong")).isInstanceOf(LockedException.class);
            assertThat(cache.duration).isEqualTo(Duration.ofSeconds(45));
            login(manager, "bob", "right");
            TenantContextHolder.setTenantId("other");
            login(manager, "alice", "right");
            TenantContextHolder.setTenantId("master");
            assertThatThrownBy(() -> login(manager, "alice", "right")).isInstanceOf(LockedException.class);
        });
    }

    @Test
    void accountStatusRejectionsDoNotTriggerTemporaryLockout() {
        runner.withPropertyValues("security.username-login.lockout.max-failures=1").run(context -> {
            final var manager = context.getBean(AuthenticationManager.class);
            assertThatThrownBy(() -> login(manager, "missing", "wrong")).isInstanceOf(BadCredentialsException.class);
            assertThatThrownBy(() -> login(manager, "disabled", "wrong")).isInstanceOf(DisabledException.class);
            assertThatThrownBy(() -> login(manager, "locked", "right")).isInstanceOf(LockedException.class);
            assertThatThrownBy(() -> login(manager, "expired", "wrong")).isInstanceOf(AccountExpiredException.class);
            assertThat(cache.locks).isZero();
        });
    }

    @Test
    void usesCurrentTenantForStandardSpringSecurityUsers() {
        runner.withPropertyValues("security.username-login.enabled=true", "security.username-login.lockout.max-failures=1")
                .run(context -> {
                    final var manager = context.getBean(AuthenticationManager.class);
                    TenantContextHolder.setTenantId("first");
                    assertThatThrownBy(() -> login(manager, "plain", "wrong")).isInstanceOf(LockedException.class);
                    TenantContextHolder.setTenantId("second");
                    login(manager, "plain", "right");
                    TenantContextHolder.setTenantId("first");
                    assertThatThrownBy(() -> login(manager, "plain", "right")).isInstanceOf(LockedException.class);
                });
    }

    @Test
    void orderedRulesCanVetoBeforePasswordAndObserveRealOutcomes() {
        runner.withUserConfiguration(Rules.class).run(context -> {
            final var manager = context.getBean(AuthenticationManager.class);
            final var rules = context.getBean(Rules.class);
            assertThatThrownBy(() -> login(manager, "alice", "wrong")).isInstanceOf(DisabledException.class);
            assertThat(rules.calls).containsExactly("first", "veto");
            rules.reject = false;
            rules.calls.clear();
            wrongPassword(manager);
            login(manager, "alice", "right");
            assertThat(rules.calls).containsExactly("first", "second", "last", "failure",
                    "first", "second", "last", "success");
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"max-failures=0", "max-failures=-1", "duration=0s", "duration=-1m"})
    void rejectsInvalidConfiguration(String setting) {
        runner.withPropertyValues("security.username-login.lockout." + setting).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasRootCauseInstanceOf(IllegalArgumentException.class);
        });
    }

    private void wrongPassword(AuthenticationManager manager) {
        assertThatThrownBy(() -> login(manager, "alice", "wrong")).isInstanceOf(BadCredentialsException.class);
    }

    private void login(AuthenticationManager manager, String name, String password) {
        assertThat(manager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(name, password))
                .isAuthenticated()).isTrue();
    }

    @Configuration(proxyBeanMethods = false)
    static class Rules {
        private final List<String> calls = new ArrayList<>();
        private boolean reject = true;

        @Bean
        @Order(20)
        PasswordLoginHandler second() {
            return account -> {
                calls.add(reject ? "veto" : "second");
                return reject ? Option.of(new DisabledException("拒绝登录")) : Option.none();
            };
        }

        @Bean
        @Order(10)
        PasswordLoginHandler first() {
            return account -> {
                assertThat(account).isEqualTo(new PasswordLoginQuery("master", "alice"));
                calls.add("first");
                return Option.none();
            };
        }

        @Bean
        PasswordLoginHandler last() {
            return new PasswordLoginHandler() {
                @Override
                public Option<AuthenticationException> check(PasswordLoginQuery account) {
                    calls.add("last");
                    return Option.none();
                }

                @Override
                public void onBadCredentials(PasswordLoginQuery account) {
                    calls.add("failure");
                }

                @Override
                public void onSuccess(PasswordLoginQuery account) {
                    calls.add("success");
                }
            };
        }
    }

    private static final class TestCache extends GuavaCacheStringOperations {
        private String lockKey;
        private Duration duration;
        private int locks;

        @Override
        public <T> Boolean setIfAbsent(String key, T value, Duration ttl) {
            lockKey = key;
            duration = ttl;
            locks++;
            return super.setIfAbsent(key, value, ttl);
        }
    }
}
