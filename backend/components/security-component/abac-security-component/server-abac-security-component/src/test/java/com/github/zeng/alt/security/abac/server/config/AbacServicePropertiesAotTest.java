package com.github.zeng.alt.security.abac.server.config;

import com.github.zeng.alt.feign.api.ServiceCallProperties;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.aot.generate.ClassNameGenerator;
import org.springframework.aot.generate.DefaultGenerationContext;
import org.springframework.aot.generate.InMemoryGeneratedFiles;
import org.springframework.aot.hint.predicate.RuntimeHintsPredicates;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.aot.ApplicationContextAotGenerator;
import org.springframework.javapoet.ClassName;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Native 必须能够绑定共享凭据和用户票据配置。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class AbacServicePropertiesAotTest {
    @Test
    void registersSharedCredentialAndUserTicketBindingHints() throws Exception {
        try (final var context = new AnnotationConfigApplicationContext()) {
            context.register(Application.class);
            final var generation = new DefaultGenerationContext(
                    new ClassNameGenerator(ClassName.get(Application.class)), new InMemoryGeneratedFiles());
            new ApplicationContextAotGenerator().processAheadOfTime(context, generation);
            assertThat(RuntimeHintsPredicates.reflection()
                    .onMethod(ServiceCallProperties.class.getMethod("setSharedCredential", String.class))
                    .test(generation.getRuntimeHints())).isTrue();
            assertThat(RuntimeHintsPredicates.reflection()
                    .onMethod(ServiceCallProperties.class.getMethod("setTicketTtl", Duration.class))
                    .test(generation.getRuntimeHints())).isTrue();
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(ServiceCallProperties.class)
    static class Application { }
}
