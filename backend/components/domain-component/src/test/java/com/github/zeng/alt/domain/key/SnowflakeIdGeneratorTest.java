package com.github.zeng.alt.domain.key;

import com.github.zeng.alt.domain.config.DomainAutoConfiguration;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashMap;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * SnowflakeIdGenerator 行为回归测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class SnowflakeIdGeneratorTest {
    @ParameterizedTest
    @ValueSource(longs = {37, 62})
    void generatedIdIncludesConfiguredMachine(long machineId) {
        final var properties = new IdGeneratorProperties();
        properties.setMachineId(machineId);
        final var configuration = new Configuration()
                .addAnnotatedClass(Example.class)
                .setProperty("hibernate.connection.url", "jdbc:h2:mem:ids")
                .setProperty("hibernate.hbm2ddl.auto", "create-drop");
        final var settings = new HashMap<String, Object>();
        final var domain = new DomainAutoConfiguration();
        domain.snowflakeHibernatePropertiesCustomizer(domain.idGenerator(properties)).customize(settings);
        configuration.getProperties().putAll(settings);
        try (var factory = configuration.buildSessionFactory()) {
            final var example = new Example();
            factory.inTransaction(session -> session.persist(example));
            assertThat(example.id & 0xffff).isEqualTo(machineId);
        }
    }

    @Entity
    static class Example {
        @Id
        @SnowflakeId
        Long id;
    }
}
