package com.github.zeng.alt.config.client;

import com.github.zeng.alt.config.ConfigSourceTemplate;
import com.github.zeng.alt.config.annotation.ConfigListener;
import com.github.zeng.alt.config.annotation.ConfigValue;
import com.github.zeng.alt.config.event.ConfigChangeEvent;
import com.github.zeng.alt.config.model.ConfigItemDTO;
import io.vavr.control.Either;
import java.nio.file.Path;
import java.util.List;
import org.aopalliance.intercept.MethodInterceptor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.aop.framework.autoproxy.BeanNameAutoProxyCreator;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 普通 Spring Bean 的 ConfigValue 注入、占位符与动态刷新。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class ConfigValueIntegrationTest {
    @TempDir
    Path directory;

    @Test
    void refreshesCustomFieldsBeforeListenersWithoutExposingBusinessValuesToSpringValue() {
        runner().run(context -> {
            assertThat(context).hasNotFailed();
            final var settings = context.getBean(Settings.class);
            assertThat(settings.enabled()).isTrue();
            assertThat(settings.placeholderEnabled).isTrue();
            assertThat(settings.limit).isEqualTo(12);
            assertThat(settings.nestedLimit).isEqualTo(12);
            assertThat(settings.initialLimit).isEqualTo(12);
            assertThat(settings.rules.limit()).isEqualTo(2);
            assertThat(settings.springEnabled).isFalse();
            assertThat(context.getEnvironment().getProperty("payment.limit")).isNull();
            context.getBean(ConfigSubscriber.class).acceptSnapshot(values("false", "24"));
            assertThat(context.getBean(Settings.class)).isSameAs(settings);
            assertThat(settings.enabled()).isFalse();
            assertThat(settings.placeholderEnabled).isFalse();
            assertThat(settings.limit).isEqualTo(24);
            assertThat(settings.nestedLimit).isEqualTo(24);
            assertThat(settings.observedLimit).isEqualTo(24);
            assertThat(settings.initialLimit).isEqualTo(12);
            assertThat(settings.springEnabled).isFalse();
        });
    }

    @Test
    void usesCustomDefaultsAfterDeletionAndLeavesSpringValueAndOtherGroupsAlone() {
        runner().withPropertyValues("payment.enabled=true", "payment.limit=999").run(context -> {
            assertThat(context).hasNotFailed();
            final var settings = context.getBean(Settings.class);
            context.getBean(ConfigSubscriber.class).acceptSnapshot(List.of());
            assertThat(settings.enabled()).isFalse();
            assertThat(settings.placeholderEnabled).isFalse();
            assertThat(settings.limit).isEqualTo(3);
            assertThat(settings.nestedLimit).isEqualTo(3);
            assertThat(settings.rules.limit()).isEqualTo(1);
            assertThat(settings.springEnabled).isTrue();
            context.getBean(ConfigSubscriber.class).acceptSnapshot(List.of(
                new ConfigItemDTO("payment.enabled", "other", "true", "text")
            ));
            assertThat(settings.enabled()).isFalse();
            assertThat(settings.placeholderEnabled).isFalse();
            assertThat(settings.springEnabled).isTrue();
        });
    }

    @Test
    void refreshesTheTargetOfAnOrdinarySpringAopProxy() {
        runner().withUserConfiguration(ProxyConfiguration.class).run(context -> {
            assertThat(context).hasNotFailed();
            final var settings = context.getBean(Settings.class);
            assertThat(AopUtils.isAopProxy(settings)).isTrue();
            assertThat(settings.enabled()).isTrue();
            context.getBean(ConfigSubscriber.class).acceptSnapshot(values("false", "24"));
            assertThat(settings.enabled()).isFalse();
            assertThat(context.getBean(Settings.class)).isSameAs(settings);
        });
    }

    @Test
    void keepsTheLastValidFieldValueOnConversionFailureAndRecoversOnTheNextUpdate() {
        runner().run(context -> {
            final var settings = context.getBean(Settings.class);
            context.getBean(ConfigSubscriber.class).acceptSnapshot(values("invalid", "24"));
            assertThat(settings.enabled()).isTrue();
            assertThat(settings.placeholderEnabled).isTrue();
            assertThat(settings.limit).isEqualTo(24);
            context.getBean(ConfigSubscriber.class).acceptSnapshot(values("false", "30"));
            assertThat(settings.enabled()).isFalse();
            assertThat(settings.limit).isEqualTo(30);
        });
    }

    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(ConfigClientAutoConfiguration.class))
                .withUserConfiguration(ValuesConfiguration.class)
                .withPropertyValues("config.client.app-code=shop", "config.client.cache-dir=" + directory,
                        "config.client.refresh-interval-ms=60000")
                .withBean(ConfigSourceTemplate.class, () -> appCode -> Either.right(values("true", "12")));
    }

    private List<ConfigItemDTO> values(String enabled, String limit) {
        return List.of(
            new ConfigItemDTO("payment.enabled", "DEFAULT_GROUP", enabled, "text"),
            new ConfigItemDTO("payment.limit", "DEFAULT_GROUP", limit, "text"),
            new ConfigItemDTO("rules", "other", "{\"limit\":2}", "json")
        );
    }

    /**
     * 普通单例的字段注入配置。
     *
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    @Configuration(proxyBeanMethods = false)
    static class ValuesConfiguration {
        @Bean
        Settings settings() {
            return new Settings();
        }
    }

    /**
     * 普通单例的代理配置。
     *
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    @Configuration(proxyBeanMethods = false)
    static class ProxyConfiguration {
        @Bean
        static BeanNameAutoProxyCreator valueProxyCreator() {
            final var creator = new BeanNameAutoProxyCreator();
            creator.setBeanNames("settings");
            creator.setProxyTargetClass(true);
            creator.setInterceptorNames("valueInterceptor");
            return creator;
        }

        @Bean
        MethodInterceptor valueInterceptor() {
            return invocation -> invocation.proceed();
        }
    }

    /**
     * 两种自定义字段写法与独立的 Spring 原生字段。
     *
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    public static class Settings {
        @ConfigValue(value = "payment.enabled", defaultValue = "false")
        private boolean enabled;
        @ConfigValue("${payment.enabled:false}")
        private boolean placeholderEnabled;
        @ConfigValue("${payment.limit:3}")
        private int limit;
        @ConfigValue("${missing.limit:${payment.limit:3}}")
        private int nestedLimit;
        @ConfigValue(value = "rules", group = "other", defaultValue = "{\"limit\":1}")
        private Rules rules;
        @Value("${payment.enabled:false}")
        private boolean springEnabled;
        private int initialLimit;
        private int observedLimit;

        @jakarta.annotation.PostConstruct
        void initialized() {
            initialLimit = limit;
        }

        public boolean enabled() {
            return enabled;
        }

        @ConfigListener(keys = {"payment.limit", "payment.enabled"})
        public void changed(ConfigChangeEvent event) {
            observedLimit = limit;
        }
    }

    /**
     * JSON 配置载荷。
     *
     * @param limit 额度
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    public record Rules(
        int limit
    ) {
    }
}
