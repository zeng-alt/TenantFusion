package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.security.api.WhiteListAccess;
import com.github.zeng.alt.security.api.WhiteListRule;
import com.github.zeng.alt.security.api.WhiteListService;
import com.github.zeng.alt.security.core.WhiteListAutoConfiguration;
import com.github.zeng.alt.security.core.WhiteListTemplate;
import io.vavr.control.Try;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.FieldSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 读取实际 admin 配置，验证登录规则与各环境公开范围。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class AdminWhiteListConfigurationTest {
    private static final List<WhiteListRule> AUTHENTICATED_REQUESTS = List.of(
            new WhiteListRule("POST", "/v1/auth/current-role/switch/operator/false"),
            new WhiteListRule("GET", "/v1/auth/admin"),
            new WhiteListRule("GET", "/v1/auth/tenant"),
            new WhiteListRule("GET", "/v1/auth/tenants"),
            new WhiteListRule("PATCH", "/v1/user/profile/7"),
            new WhiteListRule("POST", "/v1/user/profile/avatar"),
            new WhiteListRule("POST", "/v1/auth/password"),
            new WhiteListRule("GET", "/v1/user/detail"),
            new WhiteListRule("GET", "/v1/menu/resource/tree"),
            new WhiteListRule("GET", "/v1/menu/resource/validate"),
            new WhiteListRule("GET", "/v1/role/all"),
            new WhiteListRule("GET", "/v1/dict/data/all"),
            new WhiteListRule("GET", "/v1/notifications/inbox"),
            new WhiteListRule("GET", "/v1/notifications/inbox/unread"),
            new WhiteListRule("POST", "/v1/notifications/inbox/42/read"),
            new WhiteListRule("GET", "/v1/notifications/inbox/stream"),
            new WhiteListRule("GET", "/v1/notifications/inbox/poll")
    );

    @ParameterizedTest
    @FieldSource("AUTHENTICATED_REQUESTS")
    void keepsAuthenticatedRulesInBothProfiles(WhiteListRule request) {
        Stream.of("dev", "prod").forEach(profile -> runner(profile).run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(WhiteListService.class).getAuthenticated()).hasSameSizeAs(AUTHENTICATED_REQUESTS);
            final var template = context.getBean(WhiteListTemplate.class);
            assertThat(template.resolve(new MockHttpServletRequest(request.method(), request.path())))
                    .isEqualTo(WhiteListAccess.AUTHENTICATED);
            assertThat(template.resolve(new MockHttpServletRequest("DELETE", request.path())))
                    .isEqualTo(WhiteListAccess.PROTECTED);
        }));
    }

    @Test
    void developmentPropertyRulesKeepExactlyTheExistingEightPublicPaths() {
        runner("dev").run(context -> assertThat(context.getBean(WhiteListService.class).getPermitAll())
                .containsExactlyInAnyOrder(new WhiteListRule("/h2-console/**"), new WhiteListRule("/v1/test/**"),
                        new WhiteListRule("/v1/camunda-identity/**"), new WhiteListRule("/v1/auth/captcha"),
                        new WhiteListRule("/v3/api-docs/**"), new WhiteListRule("/swagger-ui/**"),
                        new WhiteListRule("/swagger-ui.html"), new WhiteListRule("/webjars/**")));
    }

    @Test
    void productionPropertyRulesKeepOnlyCaptchaPublic() {
        runner("prod").run(context -> {
            assertThat(context.getBean(WhiteListService.class).getPermitAll())
                    .containsExactly(new WhiteListRule("/v1/auth/captcha"));
            final WhiteListTemplate template = context.getBean(WhiteListTemplate.class);
            Stream.of("/v1/test/example", "/v3/api-docs/swagger-config", "/v1/camunda-identity/users/admin")
                    .forEach(path -> assertThat(template.resolve(new MockHttpServletRequest("GET", path)))
                            .isEqualTo(WhiteListAccess.PROTECTED));
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"dev", "prod"})
    void keepsConfigurationReadsListeningAndManagementProtectedInBothProfiles(String profile) {
        runner(profile).run(context -> {
            assertThat(context).hasNotFailed();
            final var whiteList = context.getBean(WhiteListTemplate.class);
            Stream.of(new WhiteListRule("GET", "/api/config/fetch"),
                    new WhiteListRule("GET", "/api/config/fetch/enabled"),
                    new WhiteListRule("POST", "/api/config/listener"),
                    new WhiteListRule("POST", "/v1/internal/notifications"),
                    new WhiteListRule("GET", "/api/config/admin/app"))
                    .forEach(rule -> assertThat(whiteList.resolve(new MockHttpServletRequest(
                            rule.method(), rule.path()))).isEqualTo(WhiteListAccess.PROTECTED));
        });
    }

    private ApplicationContextRunner runner(String profile) {
        return new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(WhiteListAutoConfiguration.class))
                .withInitializer(context -> Try.run(() -> {
                    final var loader = new YamlPropertySourceLoader();
                    loader.load("admin", new ClassPathResource("application.yml"))
                            .forEach(context.getEnvironment().getPropertySources()::addLast);
                    loader.load("profile", new ClassPathResource("application-" + profile + ".yml"))
                            .forEach(context.getEnvironment().getPropertySources()::addFirst);
                }).get());
    }
}
