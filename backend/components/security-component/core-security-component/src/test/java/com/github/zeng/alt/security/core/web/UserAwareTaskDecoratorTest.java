package com.github.zeng.alt.security.core.web;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * UserAwareTaskDecorator 行为回归测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class UserAwareTaskDecoratorTest {
    @Test
    void restoresAuthenticationAfterInlineExecution() {
        final var previous = SecurityContextHolder.getContext();
        final var user = new TestingAuthenticationToken("user", null);
        previous.setAuthentication(user);
        try {
            new UserAwareTaskDecorator().decorate(() -> SecurityContextHolder.getContext().setAuthentication(null)).run();
            assertThat(SecurityContextHolder.getContext()).isSameAs(previous);
            assertThat(previous.getAuthentication()).isSameAs(user);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
