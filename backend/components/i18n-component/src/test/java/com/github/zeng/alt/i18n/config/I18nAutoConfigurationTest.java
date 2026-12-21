package com.github.zeng.alt.i18n.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.servlet.function.ServerRequest;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * I18nAutoConfiguration 行为回归测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class I18nAutoConfigurationTest {
    @Test
    void literalRoutesWinAndFileModeIsReadOnly() {
        new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(I18nAutoConfiguration.class))
                .run(context -> {
                    final var mvc = context.getBean(org.springframework.web.servlet.function.RouterFunction.class);
                    final var flux = context.getBean(org.springframework.web.reactive.function.server.RouterFunction.class);
                    for (String suffix : List.of("code/name", "locale/zh_CN", "name/zh_CN")) {
                        final String path = "/api/i18n-messages/" + suffix;
                        final var request = ServerRequest.create(new MockHttpServletRequest("GET", path), List.of());
                        mvc.route(request).orElseThrow();
                        final var exchange = MockServerWebExchange.from(MockServerHttpRequest.get(path));
                        final var reactive = org.springframework.web.reactive.function.server.ServerRequest
                                .create(exchange, List.of());
                        flux.route(reactive).block();
                        final var expected = switch (suffix) {
                            case "code/name" -> Map.of("code", "name");
                            case "locale/zh_CN" -> Map.of("locale", "zh_CN");
                            default -> Map.of("code", "name", "locale", "zh_CN");
                        };
                        assertThat(request.pathVariables()).containsExactlyInAnyOrderEntriesOf(expected);
                        assertThat(reactive.pathVariables()).containsExactlyInAnyOrderEntriesOf(expected);
                    }
                    final String root = "/api/i18n-messages";
                    assertThat(mvc.route(ServerRequest.create(new MockHttpServletRequest("POST", root), List.of())))
                            .isEmpty();
                    final var post = MockServerWebExchange.from(MockServerHttpRequest.post(root));
                    assertThat(flux.route(org.springframework.web.reactive.function.server.ServerRequest
                            .create(post, List.of())).block()).isNull();
                });
    }
}
