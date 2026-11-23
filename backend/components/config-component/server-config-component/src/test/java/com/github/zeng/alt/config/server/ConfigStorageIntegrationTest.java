package com.github.zeng.alt.config.server;

import com.github.zeng.alt.config.ConfigException;
import com.github.zeng.alt.config.ConfigTemplate;
import com.github.zeng.alt.config.annotation.ConfigProperties;
import lombok.Data;
import com.github.zeng.alt.config.client.ConfigClientAutoConfiguration;
import com.github.zeng.alt.config.client.ConfigRemoteTemplate;
import com.github.zeng.alt.config.server.config.ServerConfigAutoConfiguration;
import com.github.zeng.alt.config.server.controller.ConfigClientController;
import com.github.zeng.alt.config.server.controller.ConfigManageController;
import com.github.zeng.alt.config.server.model.ConfigAppCmd;
import com.github.zeng.alt.config.server.model.ConfigCreateCmd;
import com.github.zeng.alt.config.server.model.ConfigUpdateCmd;
import com.github.zeng.alt.config.server.service.ConfigManageService;
import com.github.zeng.alt.config.storage.ConfigStorageTemplate;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.util.ClassUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * 自定义存储的 CRUD 及同进程客户端集成测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class ConfigStorageIntegrationTest {
    @TempDir
    Path directory;

    @Test
    void supportsCustomStorageWithoutJpaOrADataSource() {
        assertThat(ClassUtils.isPresent("jakarta.persistence.Entity", getClass().getClassLoader())).isFalse();
        runner(new MemoryConfigStorageTemplate()).run(context -> {
            assertThat(context).hasNotFailed();
            final var admin = context.getBean(ConfigManageController.class);
            final Long appId = admin.createApp(new ConfigAppCmd("shop", "Shop", null)).getData().appId();
            assertThat(admin.listApps().getData()).hasSize(1);
            assertThat(admin.getApp("shop").getData().appId()).isEqualTo(appId);
            final Long id = admin.createConfig(new ConfigCreateCmd("shop", "enabled", null, "true", "text", null))
                    .getData().configId();
            assertThat(admin.listConfigs("shop").getData()).hasSize(1);
            admin.updateConfig(id, new ConfigUpdateCmd("false", null, null));
            final var client = context.getBean(ConfigClientController.class);
            assertThat(client.fetchConfig("shop", "enabled", "DEFAULT_GROUP").getData().getContent()).isEqualTo("false");
            assertThat(client.fetchConfigs("shop", null).getData().getFirst().getContent()).isEqualTo("false");
            admin.deleteConfig(id);
            assertThat(client.fetchConfigs("shop", null).getData()).isEmpty();
        });
    }

    @Test
    void notifiesTheLocalClientOnlyAfterSuccessfulStorageExecution() {
        final var storage = spy(new MemoryConfigStorageTemplate());
        final var remote = mock(ConfigRemoteTemplate.class);
        runner(storage).withConfiguration(AutoConfigurations.of(ConfigClientAutoConfiguration.class))
                .withUserConfiguration(PaymentSettings.class)
                .withBean(ConfigRemoteTemplate.class, () -> remote)
                .withPropertyValues("config.client.app-code=shop", "config.client.cache-dir=" + directory)
                .run(context -> {
                    final var manage = context.getBean(ConfigManageService.class);
                    final var config = context.getBean(ConfigTemplate.class);
                    manage.createApp(new ConfigAppCmd("shop", null, null)).get();
                    final Long id = manage.create(new ConfigCreateCmd(
                        "shop",
                        "payment.enabled",
                        null,
                        "true",
                        "text",
                        null
                    ))
                            .get().configId();
                    assertThat(context.getBean(PaymentSettings.class).isEnabled()).isTrue();
                    doThrow(new ConfigException("storage failed")).when(storage).updateConfig(any());
                    assertThatThrownBy(() -> manage.update(id, new ConfigUpdateCmd("false", null, null)))
                            .isInstanceOf(ConfigException.class);
                    assertThat(config.opsForValue().getBoolean("payment.enabled").get()).isTrue();
                    assertThat(context.getBean(PaymentSettings.class).isEnabled()).isTrue();
                    verifyNoInteractions(remote);
                });
    }

    @Test
    void preservesLegacyReadsAndReportsExpectedBusinessFailures() {
        runner(new MemoryConfigStorageTemplate()).run(context -> {
            final var manage = context.getBean(ConfigManageService.class);
            final Long appId = manage.createApp(new ConfigAppCmd("shop", null, null)).get().appId();
            final Long id = manage.createConfig(appId, "enabled", null, "true", "text", null).configId();
            assertThat(manage.getConfig(appId, "enabled", null).content()).isEqualTo("true");
            assertThat(manage.getConfigs(appId, List.of("enabled"))).hasSize(1);
            assertThat(manage.getAllConfigs(appId)).hasSize(1);
            assertThat(manage.createApp(new ConfigAppCmd("shop", null, null)).isLeft()).isTrue();
            assertThat(manage.create(new ConfigCreateCmd("shop", "enabled", null, "x", "text", null)).isLeft()).isTrue();
            manage.updateConfig(id, "false", null, "operator");
            manage.deleteConfig(id);
            assertThat(manage.listByAppId(appId).getFirst().status()).isEqualTo("deleted");
        });
    }

    /**
     * 自定义存储和客户端共用的配置类。
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    @Data
    @ConfigProperties(prefix = "payment")
    public static class PaymentSettings {
        private boolean enabled;
    }

    private ApplicationContextRunner runner(ConfigStorageTemplate storage) {
        return new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(ServerConfigAutoConfiguration.class))
                .withBean(ConfigStorageTemplate.class, () -> storage);
    }
}
