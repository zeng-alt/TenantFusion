package com.github.zeng.alt.domain.key;

import com.github.zeng.alt.domain.config.DomainAutoConfiguration;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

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

    @Test
    void derivesLimitsFromBoundWidths() {
        final var properties = bind(4, 20);
        assertThat(properties.getMaxNumberSequenceBit()).isEqualTo(15);
        assertThat(properties.getMaxNumberMachineIdBit()).isEqualTo(1_048_575);
        properties.setMachineId(1_048_575);
        assertThat(new IdGenerator(properties).nextId() & 0xfffff).isEqualTo(1_048_575);
    }

    @Test
    void rejectsInvalidBoundWidthsAndMachine() {
        assertThatThrownBy(() -> new IdGenerator(bind(5, 20))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new IdGenerator(bind(0, 24))).isInstanceOf(IllegalArgumentException.class);
        final var properties = bind(12, 12);
        assertThatThrownBy(() -> {
            properties.setMachineId(4096);
            new IdGenerator(properties);
        }).isInstanceOf(IllegalArgumentException.class);
    }

    private IdGeneratorProperties bind(int sequence, int machine) {
        return new Binder(new MapConfigurationPropertySource(Map.of(
                "id.length-sequence-bit", sequence,
                "id.length-machine-id-bit", machine
        ))).bind("id", IdGeneratorProperties.class).get();
    }

    @Test
    void neverSpillsTheSequenceIntoTimeBits() {
        final var properties = bind(4, 20);
        properties.setWaitForNextTimeBitSlotIfUnusual(false);
        final var clock = Clock.fixed(Instant.ofEpochMilli(1_800_000_000_010L), ZoneOffset.UTC);
        final var generator = new IdGenerator(properties, clock);
        properties.setLengthSequenceBit(8);
        assertThat(LongStream.generate(generator::nextId).limit(16).distinct().count()).isEqualTo(16);
        assertThatThrownBy(generator::nextId).hasMessageContaining("SEQUENCE_FULL");
    }

    @Test
    void waitsForANewTimeSlotAndResetsSequence() {
        final var properties = bind(1, 23);
        final var clock = mock(Clock.class);
        final long now = 1_800_000_000_010L;
        when(clock.millis()).thenReturn(now, now, now, now + 10);
        final var generator = new IdGenerator(properties, clock);
        final long first = generator.nextId();
        assertThat(generator.nextId()).isEqualTo(first + (1L << 23));
        assertThat(generator.nextId()).isEqualTo(first + (1L << 24));
    }

    @Test
    void rejectsClockRollbackWhenWaitingIsDisabled() {
        final var properties = new IdGeneratorProperties();
        properties.setWaitForNextTimeBitSlotIfUnusual(false);
        final var clock = mock(Clock.class);
        when(clock.millis()).thenReturn(1_800_000_000_010L, 1_800_000_000_000L);
        final var generator = new IdGenerator(properties, clock);
        generator.nextId();
        assertThatThrownBy(generator::nextId).hasMessageContaining("CLOCK_BACKWARD");
    }

    @Test
    void preservesTheEpochUnitsAndRejectsOutOfRangeTimestamps() {
        final var properties = new IdGeneratorProperties(8, 16);
        properties.setStartTimestampByUnixTimestamp(10);
        final var clock = mock(Clock.class);
        when(clock.millis()).thenReturn(10_010L, 9_990L, (1001 + IdGeneratorProperties.MAX_NUMBER_TIME_BIT_SLOT) * 10);
        assertThat(new IdGenerator(properties, clock).nextId()).isEqualTo(1L << 24);
        properties.setStartTimestampByMilsec(10_000);
        assertThatThrownBy(new IdGenerator(properties, clock)::nextId).hasMessageContaining("CLOCK_BACKWARD");
        assertThatThrownBy(new IdGenerator(properties, clock)::nextId).hasMessageContaining("TIME_BIT_SLOT_NUMBER_REACH_MAX");
    }
}
