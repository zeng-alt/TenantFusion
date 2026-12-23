package com.github.zeng.alt.notification.sse;

import com.github.zeng.alt.notification.Notification;
import com.github.zeng.alt.notification.server.InboxChanges;
import com.github.zeng.alt.notification.server.NotificationController;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.awaitility.Awaitility.await;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证Sse通道的账号及租户过滤。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class SseTest {
    @AfterEach
    void clear() {
        TenantContextHolder.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void notifiesOnlyTheCurrentRecipient() {
        final var user = SecurityUser.withUsername("alice").tenant("master").id("1").password("unused").roles().build();
        TenantContextHolder.setTenantId("master");
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(user, "", user.getAuthorities()));
        final var changes = new InboxChanges();
        new WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(SseNotificationAutoConfiguration.class))
                .withBean(InboxChanges.class, () -> changes)
                .run(context -> {
                    final var mvc = MockMvcBuilders.standaloneSetup(
                            context.getBean(SseNotificationController.class)).build();
                    final var result = mvc.perform(get(NotificationController.INBOX + "/stream"))
                            .andExpect(request().asyncStarted()).andReturn();
                    final var notice = Notification.builder().tenant("master").recipient("alice")
                            .category("export").subject("visible").content("report ready")
                            .targetPath("/reports").persistent(false).build();
                    changes.afterCommit(notice.toBuilder().tenant("other").subject("hidden").build());
                    changes.afterCommit(notice.toBuilder().recipient("bob").subject("hidden").build());
                    changes.afterCommit(notice);
                    await().untilAsserted(() -> assertThat(result.getResponse().getContentAsString())
                            .startsWith("data:ready\n\ndata:")
                            .contains("visible", "report ready", "/reports", "\"persistent\":false")
                            .doesNotContain("hidden", "recipient", "master", "dedupKey"));
                    result.getRequest().getAsyncContext().complete();
                });
    }
}
