package com.github.zeng.alt.admin.infrastructure.security;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.github.zeng.alt.admin.domain.command.handler.UserCommandHandler;
import com.github.zeng.alt.admin.domain.command.handler.UserRoleCommandHandler;
import com.github.zeng.alt.admin.domain.port.security.UserAccountSecurity;
import com.github.zeng.alt.admin.infrastructure.entity.User;
import com.github.zeng.alt.admin.infrastructure.repository.JpaUserAccountRepository;
import com.github.zeng.alt.admin.infrastructure.repository.UserAccountMapper;
import com.github.zeng.alt.admin.infrastructure.repository.UserRepository;
import com.github.zeng.alt.admin.interfaces.mapper.UserCommandMapper;
import com.github.zeng.alt.admin.query.api.dto.PatchProfileDto;
import com.github.zeng.alt.security.api.AuthHelper;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.core.WhiteListAutoConfiguration;
import com.github.zeng.alt.security.core.properties.SecurityProperties;
import com.github.zeng.alt.security.core.web.config.WebSecurityAutoConfiguration;
import com.github.zeng.alt.security.jwt.JwtAuthAutoConfiguration;
import com.github.zeng.alt.security.jwt.JwtStorage;
import com.github.zeng.alt.security.jwt.JwtTokenProvider;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import com.github.zeng.alt.tenant.api.TenantSingleDataSourceProvider;
import io.vavr.control.Option;
import io.vavr.control.Try;
import jakarta.persistence.EntityManager;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mapstruct.factory.Mappers;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.servlet.handler.HandlerMappingIntrospector;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 完整 admin 安全链中，撤销会话后不能凭旧 JWT 修改本人资料。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class JwtAccountStatusTest {
    @AfterEach
    void clearContexts() {
        SecurityContextHolder.clearContext();
        TenantContextHolder.clear();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void shouldAllowProfileWriteOnlyWhileAccessTokenIsCached(boolean cached) {
        final var users = mock(UserRepository.class);
        final var user = new User();
        user.setUserId(7L);
        user.setUsername("review-user");
        user.setPassword("unused");
        user.setTenantBy("t001");
        user.setEnabled(true);
        when(users.findById(7L)).thenReturn(Option.of(user));
        final var entities = mock(EntityManager.class);
        when(entities.getReference(User.class, 7L)).thenReturn(user);
        when(users.save(user)).thenReturn(user);
        final var accounts = new JpaUserAccountRepository(users, entities, Mappers.getMapper(UserAccountMapper.class));
        final var handler = new UserCommandHandler(accounts, mock(UserRoleCommandHandler.class),
                mock(UserAccountSecurity.class), mock(PasswordEncoder.class), mock(AuthHelper.class));
        final var mapper = Mappers.getMapper(UserCommandMapper.class);
        runner(users, cached).run(context -> {
            assertThat(context).hasNotFailed();
            final String access = context.getBean(JwtTokenProvider.class).createToken(SecurityUser
                    .withUsername("review-user").id("7").tenant("t001").password("unused").roles().build());
            final var request = new MockHttpServletRequest("PATCH", "/v1/user/profile/7");
            request.setServletPath("/v1/user/profile/7");
            request.addHeader("Authorization", "Bearer " + access);
            final var response = new MockHttpServletResponse();
            final var reached = new AtomicBoolean();
            final var profile = new PatchProfileDto();
            profile.setNickName("updated");
            context.getBean("springSecurityFilterChain", Filter.class).doFilter(request, response, (req, res) -> {
                reached.set(true);
                assertThat(handler.patchProfile(7L, mapper.toProfile(profile)).get()).isEqualTo(7L);
            });
            assertThat(reached.get()).isEqualTo(cached);
            verify(users, never()).findByUsername(anyString());
            if (cached) {
                verify(users).save(user);
                assertThat(user.getNickName()).isEqualTo("updated");
                return;
            }
            assertThat(response.getStatus()).isEqualTo(401);
            verify(users, never()).save(user);
        });
    }

    private WebApplicationContextRunner runner(UserRepository users, boolean cached) {
        final byte[] secret = new byte[192];
        new SecureRandom().nextBytes(secret);
        final var storage = mock(JwtStorage.class);
        when(storage.hasToken(anyString())).thenReturn(cached);
        return new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(
                        WebSecurityAutoConfiguration.class, JwtAuthAutoConfiguration.class, WhiteListAutoConfiguration.class))
                .withInitializer(context -> Try.run(() -> new YamlPropertySourceLoader()
                        .load("admin", new ClassPathResource("application.yml"))
                        .forEach(context.getEnvironment().getPropertySources()::addLast)).get())
                .withPropertyValues("security.username-login.enabled=false", "security.jwt-auth.authentication=true",
                        "security.jwt-auth.validation=true",
                        "security.jwt-auth.base64-secret=" + Base64.getEncoder().encodeToString(secret))
                .withBean(SecurityProperties.class, SecurityProperties::new)
                .withBean(ObjectMapper.class, () -> JsonMapper.builder().build())
                .withBean(JwtStorage.class, () -> storage)
                .withBean(AuthenticationManager.class, () -> authentication -> authentication)
                .withBean(UserDetailsService.class, () -> new UserDetailsServiceImpl(users,
                        new StaticListableBeanFactory().getBeanProvider(TenantSingleDataSourceProvider.class)))
                .withBean("mvcHandlerMappingIntrospector", HandlerMappingIntrospector.class,
                        HandlerMappingIntrospector::new);
    }
}
