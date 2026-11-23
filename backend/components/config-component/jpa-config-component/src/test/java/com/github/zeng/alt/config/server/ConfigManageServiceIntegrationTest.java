package com.github.zeng.alt.config.server;

import com.github.zeng.alt.config.ConfigTemplate;
import com.github.zeng.alt.config.client.ConfigClientAutoConfiguration;
import com.github.zeng.alt.config.client.ConfigRemoteTemplate;
import com.github.zeng.alt.config.jpa.JpaConfigAutoConfiguration;
import com.github.zeng.alt.config.jpa.mapper.JpaConfigMapper;
import com.github.zeng.alt.config.server.config.ServerConfigAutoConfiguration;
import com.github.zeng.alt.config.server.controller.ConfigClientController;
import com.github.zeng.alt.config.server.controller.ConfigManageController;
import com.github.zeng.alt.config.server.model.ConfigAppCmd;
import com.github.zeng.alt.config.server.model.ConfigCategoryCmd;
import com.github.zeng.alt.config.server.model.ConfigCreateCmd;
import com.github.zeng.alt.config.server.model.ConfigUpdateCmd;
import com.github.zeng.alt.config.server.service.ConfigCategoryService;
import com.github.zeng.alt.config.server.service.ConfigManageService;
import com.github.zeng.alt.config.storage.ConfigStorageTemplate;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.transaction.autoconfigure.TransactionAutoConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * 配置保存、事务以及同服务双角色集成测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class ConfigManageServiceIntegrationTest {
    @TempDir
    Path directory;

    @Test
    void preservesJpaAuditingAndCategoryMaintenanceWithDirectSaves() {
        final var currentUser = new AtomicReference<>("creator");
        runner().withUserConfiguration(AuditingConfiguration.class)
                .withBean(AuditorAware.class, () -> (AuditorAware<String>)
                        () -> Optional.of(currentUser.get())).run(context -> {
                    final var manage = context.getBean(ConfigManageService.class);
                    final var categories = context.getBean(ConfigCategoryService.class);
                    final var app = manage.createApp(new ConfigAppCmd("audit", "审计", null)).get();
                    final var category = categories.create(new ConfigCategoryCmd("audit", null, "支付", 0)).get();
                    final var config = manage.create(new ConfigCreateCmd(
                        "audit", "enabled", null, "true", "text", null, "开关", "BOOLEAN", category.categoryId()
                    )).get();
                    assertThat(app.createdBy()).isEqualTo("creator");
                    assertThat(config.createdBy()).isEqualTo("creator");
                    assertThat(category.createdBy()).isEqualTo("creator");
                    currentUser.set("editor");
                    final var updated = manage.update(config.configId(), new ConfigUpdateCmd("false", null, "forged")).get();
                    assertThat(updated.createdBy()).isEqualTo("creator");
                    assertThat(updated.createdDate()).isEqualTo(config.createdDate());
                    assertThat(updated.lastModifiedBy()).isEqualTo("editor");
                    final var renamed = categories.update(category.categoryId(),
                            new ConfigCategoryCmd("audit", null, "支付参数", 1)).get();
                    assertThat(renamed.createdBy()).isEqualTo("creator");
                    assertThat(renamed.lastModifiedBy()).isEqualTo("editor");
                    assertThat(categories.list("audit").get()).hasSize(1);
                    assertThat(categories.delete(category.categoryId()).isLeft()).isTrue();
                    manage.delete(config.configId()).get();
                    assertThat(categories.delete(category.categoryId()).isRight()).isTrue();
                    assertThat(categories.list("audit").get()).isEmpty();
                });
    }

    @Test
    void readsSavedConfigurationImmediately() {
        runner().run(context -> {
            assertThat(context).hasNotFailed();
            final var manage = context.getBean(ConfigManageService.class);
            manage.createApp(new ConfigAppCmd("shop", "Shop", null)).get();
            final Long id = manage.create(new ConfigCreateCmd("shop", "enabled", "payment", "true", "text", null))
                    .get().configId();
            manage.update(id, new ConfigUpdateCmd("false", null, null)).get();
            assertThat(context.getBean(ConfigClientController.class).fetchConfigs("shop", null).getData()
                    .getFirst().getContent()).isEqualTo("false");
        });
    }

    @Test
    void commitsLocalUpdatesWithoutHttpAndDoesNotLeakRolledBackTransactions() {
        final ConfigRemoteTemplate remote = mock(ConfigRemoteTemplate.class);
        runner().withConfiguration(AutoConfigurations.of(ConfigClientAutoConfiguration.class))
                .withBean(ConfigRemoteTemplate.class, () -> remote)
                .withPropertyValues(
                    "config.client.app-code=shop",
                    "config.client.retry-delay-ms=60000",
                    "config.client.cache-dir=" + directory
                )
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    final var manage = context.getBean(ConfigManageService.class);
                    final var config = context.getBean(ConfigTemplate.class).group("payment");
                    manage.createApp(new ConfigAppCmd("shop", "Shop", null)).get();
                    final Long id = manage.create(new ConfigCreateCmd(
                        "shop",
                        "enabled",
                        "payment",
                        "true",
                        "text",
                        null
                    ))
                            .get().configId();
                    assertThat(config.opsForValue().getBoolean("enabled").get()).isTrue();
                    new TransactionTemplate(context.getBean(PlatformTransactionManager.class)).execute(status -> {
                        manage.update(id, new ConfigUpdateCmd("false", null, null)).get();
                        assertThat(config.opsForValue().getBoolean("enabled").get()).isTrue();
                        status.setRollbackOnly();
                        return null;
                    });
                    assertThat(config.opsForValue().getBoolean("enabled").get()).isTrue();
                    manage.update(id, new ConfigUpdateCmd("false", null, null)).get();
                    assertThat(config.opsForValue().getBoolean("enabled").get()).isFalse();
                    manage.delete(id).get();
                    assertThat(config.opsForValue().getString("enabled").isEmpty()).isTrue();
                    verifyNoInteractions(remote);
                });
    }

    @Test
    void supportsTheLegacyServiceApiAndReportsBusinessFailures() {
        runner().run(context -> {
            final var manage = context.getBean(ConfigManageService.class);
            final Long appId = manage.createApp(new ConfigAppCmd("shop", "Shop", null)).get().appId();
            final var config = manage.createConfig(appId, "enabled", null, "true", "text", "first");
            final Long id = config.configId();
            assertThat(manage.getConfig(appId, "enabled", null).content()).isEqualTo("true");
            assertThat(manage.getConfigs(appId, List.of("enabled"))).hasSize(1);
            assertThat(manage.getAllConfigs(appId)).hasSize(1);
            assertThat(manage.createApp(new ConfigAppCmd("shop", null, null)).isLeft()).isTrue();
            assertThat(manage.create(new ConfigCreateCmd("shop", "enabled", null, "x", "text", null)).isLeft()).isTrue();
            manage.updateConfig(id, "false", "second", "operator");
            manage.deleteConfig(id);
            assertThat(manage.listByAppId(appId).getFirst().status()).isEqualTo("deleted");
        });
    }

    @Test
    void exposesTheCompleteManageWorkflow() {
        runner().run(context -> {
            final var admin = context.getBean(ConfigManageController.class);
            assertThat(admin.createApp(new ConfigAppCmd("shop", "Shop", null)).getStatus()).isEqualTo(200);
            assertThat(admin.listApps().getData()).hasSize(1);
            assertThat(admin.getApp("shop").getData().appCode()).isEqualTo("shop");
            final Long id = admin.createConfig(new ConfigCreateCmd("shop", "enabled", null, "true", "text", null))
                    .getData().configId();
            assertThat(admin.listConfigs("shop").getData()).hasSize(1);
            admin.updateConfig(id, new ConfigUpdateCmd("false", null, null));
            final var client = context.getBean(ConfigClientController.class);
            assertThat(client.fetchConfig("shop", "enabled", "DEFAULT_GROUP").getData().getContent()).isEqualTo("false");
            assertThat(client.fetchConfig("shop", "missing", "DEFAULT_GROUP").getStatus()).isEqualTo(600);
            assertThat(client.fetchConfigs("shop", List.of("missing")).getData()).isEmpty();
            assertThat(admin.deleteConfig(id).getStatus()).isEqualTo(200);
        });
    }

    @Test
    void installsTheSchemaAndValidatesItAgainstTheEntityMappings() {
        runner().withBean(
            DataSource.class,
            () -> {
                final var source = new DriverManagerDataSource(
                    "jdbc:h2:mem:schema_" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1",
                    "sa",
                    ""
                );
                new ResourceDatabasePopulator(new ClassPathResource("db/config/schema.sql")).execute(source);
                new ResourceDatabasePopulator(new ClassPathResource("db/config/upgrade-direct-config.sql"),
                        new ClassPathResource("db/config/upgrade-categories.sql")).execute(source);
                return source;
            }
        ).withPropertyValues("spring.jpa.hibernate.ddl-auto=validate").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(ConfigManageService.class);
        });
    }

    @Test
    void backsOffWhenTheApplicationProvidesItsOwnStorage() {
        final ConfigStorageTemplate storage = mock(ConfigStorageTemplate.class);
        new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(
            JpaConfigAutoConfiguration.class,
            ServerConfigAutoConfiguration.class
        )).withBean(ConfigStorageTemplate.class, () -> storage).run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(ConfigStorageTemplate.class);
            assertThat(context.getBean(ConfigStorageTemplate.class)).isSameAs(storage);
            assertThat(context).doesNotHaveBean(JpaConfigMapper.class);
        });
    }

    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(
            DataSourceAutoConfiguration.class,
            HibernateJpaAutoConfiguration.class,
            DataJpaRepositoriesAutoConfiguration.class,
            TransactionAutoConfiguration.class,
            ServerConfigAutoConfiguration.class,
            JpaConfigAutoConfiguration.class
        )).withPropertyValues(
            "spring.datasource.url=jdbc:h2:mem:config_" + UUID.randomUUID(),
            "spring.jpa.hibernate.ddl-auto=create-drop",
            "spring.jpa.open-in-view=false"
        );
    }

    /**
     * 与宿主一致地开启 JPA 实体审计。
     *
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    @Configuration(proxyBeanMethods = false)
    @EnableJpaAuditing
    static class AuditingConfiguration {
    }
}
