package com.github.zeng.alt.config.jdbc;

import com.github.zeng.alt.config.server.config.ServerConfigAutoConfiguration;
import com.github.zeng.alt.config.server.model.ConfigAppCmd;
import com.github.zeng.alt.config.server.model.ConfigCategoryCmd;
import com.github.zeng.alt.config.server.model.ConfigCreateCmd;
import com.github.zeng.alt.config.server.model.ConfigPageQuery;
import com.github.zeng.alt.config.server.service.ConfigCategoryService;
import com.github.zeng.alt.config.server.service.ConfigManageService;
import com.github.zeng.alt.config.server.service.ConfigQueryService;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 分类树、父级过滤及分类删除规则的数据库集成测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class ConfigCategoryIntegrationTest {
    @Test
    void maintainsTheCategoryTreeAndQueriesDescendantParameters() {
        new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(
            DataSourceTransactionManagerAutoConfiguration.class, JdbcConfigAutoConfiguration.class,
            ServerConfigAutoConfiguration.class
        )).withBean(DataSource.class, () -> {
            final var source = new DriverManagerDataSource(
                "jdbc:h2:mem:category_" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", ""
            );
            new ResourceDatabasePopulator(new ClassPathResource("db/config/schema.sql"),
                    new ClassPathResource("db/config/upgrade-categories.sql")).execute(source);
            return source;
        }).run(context -> {
            assertThat(context).hasNotFailed();
            final var manage = context.getBean(ConfigManageService.class);
            final var categories = context.getBean(ConfigCategoryService.class);
            final var queries = context.getBean(ConfigQueryService.class);
            manage.createApp(new ConfigAppCmd("admin", "内部配置", null)).get();
            final var payment = categories.create(new ConfigCategoryCmd("admin", null, "支付配置", 0)).get();
            final var wechat = categories.create(new ConfigCategoryCmd("admin", payment.categoryId(), "微信支付", 0)).get();
            final Long configId = manage.create(new ConfigCreateCmd(
                "admin", "merchant-id", null, "merchant", "text", null, "商户号", "STRING", wechat.categoryId()
            )).get().configId();
            assertThat(categories.update(payment.categoryId(),
                    new ConfigCategoryCmd("admin", wechat.categoryId(), "循环父级", 0)).isLeft()).isTrue();
            assertThat(queries.page(new ConfigPageQuery("admin", null, null, 1, 20, payment.categoryId()))
                    .get().total()).isEqualTo(1);
            categories.update(wechat.categoryId(),
                    new ConfigCategoryCmd("admin", payment.categoryId(), "微信商户支付", 1)).get();
            assertThat(queries.page(new ConfigPageQuery("admin", null, null, 1, 20, payment.categoryId()))
                    .get().total()).isEqualTo(1);
            assertThat(categories.delete(payment.categoryId()).isLeft()).isTrue();
            assertThat(categories.delete(wechat.categoryId()).isLeft()).isTrue();
            final var empty = categories.create(new ConfigCategoryCmd("admin", null, "空分类", 0)).get();
            assertThat(categories.delete(empty.categoryId()).isRight()).isTrue();
            assertThat(categories.list("admin").get()).hasSize(2);
            manage.delete(configId).get();
            assertThat(categories.delete(wechat.categoryId()).isRight()).isTrue();
            assertThat(categories.delete(payment.categoryId()).isRight()).isTrue();
        });
    }
}
