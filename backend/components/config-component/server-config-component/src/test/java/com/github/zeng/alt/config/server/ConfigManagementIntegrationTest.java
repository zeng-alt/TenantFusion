package com.github.zeng.alt.config.server;

import com.github.zeng.alt.config.server.config.ServerConfigAutoConfiguration;
import com.github.zeng.alt.config.server.controller.ConfigCategoryController;
import com.github.zeng.alt.config.server.controller.ConfigQueryController;
import com.github.zeng.alt.config.server.model.ConfigAppCmd;
import com.github.zeng.alt.config.server.model.ConfigCategoryCmd;
import com.github.zeng.alt.config.server.model.ConfigCreateCmd;
import com.github.zeng.alt.config.server.model.ConfigPageQuery;
import com.github.zeng.alt.config.server.service.ConfigCategoryService;
import com.github.zeng.alt.config.server.service.ConfigManageService;
import com.github.zeng.alt.config.storage.ConfigStorageTemplate;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 当前配置与分类管理在自定义存储上的集成行为。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class ConfigManagementIntegrationTest {
    @Test
    void queriesCurrentParametersAndAllowsDeletingCategoriesAfterTheirParametersAreDeleted() {
        runner().run(context -> {
            final var manage = context.getBean(ConfigManageService.class);
            final var categories = context.getBean(ConfigCategoryController.class);
            final var queries = context.getBean(ConfigQueryController.class);
            manage.createApp(new ConfigAppCmd("admin", "后台", null)).get();
            final var parent = categories.create(new ConfigCategoryCmd("admin", null, "支付", 0)).getData();
            final var child = categories.create(new ConfigCategoryCmd("admin", parent.categoryId(), "微信", 1)).getData();
            final Long id = manage.create(new ConfigCreateCmd(
                "admin", "merchant.id", null, "merchant", "text", null, "商户号", "STRING", child.categoryId()
            )).get().configId();
            final var page = queries.page(new ConfigPageQuery("admin", null, "商户", 1, 20, parent.categoryId())).getData();
            assertThat(page.total()).isEqualTo(1);
            assertThat(page.records().getFirst().config().content()).isEqualTo("merchant");
            assertThat(page.categoryCounts()).containsEntry(child.categoryId(), 1L);
            categories.update(child.categoryId(), new ConfigCategoryCmd("admin", parent.categoryId(), "微信支付", 2));
            assertThat(categories.list("admin").getData()).hasSize(2);
            assertThat(categories.delete(parent.categoryId()).getStatus()).isEqualTo(600);
            assertThat(categories.delete(child.categoryId()).getStatus()).isEqualTo(600);
            manage.delete(id).get();
            assertThat(queries.page(new ConfigPageQuery("admin", null, null, 1, 20, null)).getData().total()).isZero();
            assertThat(categories.delete(child.categoryId()).getStatus()).isEqualTo(200);
            assertThat(categories.delete(parent.categoryId()).getStatus()).isEqualTo(200);
        });
    }

    @Test
    void rejectsInvalidCategoryAssignmentsWithoutChangingCurrentConfiguration() {
        runner().run(context -> {
            final var manage = context.getBean(ConfigManageService.class);
            final var categories = context.getBean(ConfigCategoryService.class);
            manage.createApp(new ConfigAppCmd("admin", "后台", null)).get();
            manage.createApp(new ConfigAppCmd("other", "其他应用", null)).get();
            final var parent = categories.create(new ConfigCategoryCmd("admin", null, "支付", 0)).get();
            final var child = categories.create(new ConfigCategoryCmd("admin", parent.categoryId(), "微信", 0)).get();
            assertThat(categories.create(new ConfigCategoryCmd("admin", null, "支付", 0)).isLeft()).isTrue();
            assertThat(categories.create(new ConfigCategoryCmd("admin", Long.MAX_VALUE, "缺失父级", 0)).isLeft()).isTrue();
            assertThat(categories.update(parent.categoryId(),
                    new ConfigCategoryCmd("admin", child.categoryId(), "循环", 0)).isLeft()).isTrue();
            assertThat(categories.update(child.categoryId(),
                    new ConfigCategoryCmd("other", null, "其他应用", 0)).isLeft()).isTrue();
            assertThat(manage.create(new ConfigCreateCmd(
                "other", "merchant.id", null, "merchant", "text", null, "商户号", "STRING", child.categoryId()
            )).isLeft()).isTrue();
            assertThat(categories.listIds("admin", Long.MAX_VALUE).isLeft()).isTrue();
            assertThat(manage.listByAppId(manage.getApp("other").get().appId())).isEmpty();
        });
    }

    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(ServerConfigAutoConfiguration.class))
                .withBean(ConfigStorageTemplate.class, MemoryConfigStorageTemplate::new);
    }
}
