package com.github.zeng.alt.config.server;

import com.github.zeng.alt.config.server.controller.ConfigLongPollController;
import com.github.zeng.alt.config.server.controller.ConfigManageController;
import com.github.zeng.alt.config.server.listener.ConfigLongPollManager;
import com.github.zeng.alt.config.server.model.ConfigUpdateCmd;
import com.github.zeng.alt.config.server.service.ConfigManageService;
import com.github.zeng.alt.config.storage.model.ConfigEntryDto;
import io.vavr.control.Either;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.request.async.DeferredResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * REST 命令绑定和长轮询隔离测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class ConfigControllerTest {
    @Test
    void acceptsLongIdsAndRejectsMissingRequiredContent() throws Exception {
        final var manage = mock(ConfigManageService.class);
        when(manage.update(eq(4000000000L), any(ConfigUpdateCmd.class)))
                .thenReturn(Either.right(ConfigEntryDto.builder().build()));
        final var mvc = MockMvcBuilders.standaloneSetup(new ConfigManageController(manage)).build();

        mvc.perform(put("/api/config/admin/config/4000000000").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"true\"}"))
                .andExpect(status().isOk());
        final var command = ArgumentCaptor.forClass(ConfigUpdateCmd.class);
        verify(manage).update(eq(4000000000L), command.capture());
        assertThat(command.getValue().content()).isEqualTo("true");
        mvc.perform(post("/api/config/admin/publish")).andExpect(status().isNotFound());
        mvc.perform(post("/api/config/admin/rollback")).andExpect(status().isNotFound());
        mvc.perform(post("/api/config/admin/config").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"appCode\":\"shop\",\"dataId\":\"enabled\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void notifiesOnlyTheMatchingApplication() {
        final var manager = new ConfigLongPollManager();
        final var controller = new ConfigLongPollController(manager);
        final DeferredResult<List<String>> shop = controller.listen("shop", 30000);
        final DeferredResult<List<String>> other = controller.listen("other", 30000);

        manager.notifyClients("shop", List.of("enabled"));

        assertThat(shop.getResult()).isEqualTo(List.of("enabled"));
        assertThat(other.hasResult()).isFalse();
        manager.notifyClients("shop", List.of("next"));
        assertThat(shop.getResult()).isEqualTo(List.of("enabled"));
    }
}
