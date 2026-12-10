package com.github.zeng.alt.event.jdbc;

import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.namastack.outbox.Outbox;
import io.namastack.outbox.annotation.OutboxHandler;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.test.context.TestConstructor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * 固定 schema 的原生 JDBC 事件事务、上下文和重试回归。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@SpringBootTest(classes = EventJdbcIntegrationTest.Application.class, properties = {
        "spring.main.web-application-type=none", "spring.application.name=event-test",
        "spring.datasource.url=jdbc:h2:mem:fixed_event_schema;DB_CLOSE_DELAY=-1",
        "spring.liquibase.enabled=false", "spring.jpa.hibernate.ddl-auto=none",
        "alt.event.store.schema=event_test",
        "spring.modulith.events.completion-mode=archive",
        "spring.modulith.events.jdbc.schema=event_test",
        "spring.modulith.events.jdbc.schema-initialization.enabled=false",
        "spring.modulith.events.externalization.mode=outbox",
        "namastack.outbox.jdbc.schema-name=event_test",
        "namastack.outbox.jdbc.schema-initialization.enabled=false",
        "namastack.outbox.polling.fixed.interval=50ms",
        "namastack.outbox.retry.max-retries=1",
        "namastack.outbox.retry.policy=fixed", "namastack.outbox.retry.fixed.delay=50ms",
        "namastack.outbox.instance.graceful-shutdown-timeout=0s"
})
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class EventJdbcIntegrationTest {
    private final JdbcTemplate jdbc;
    private final ApplicationEventPublisher events;
    private final Outbox outbox;
    private final PlatformTransactionManager transactions;
    private final EventManagementService management;
    private final Handlers handlers;

    @AfterEach
    void clear() {
        TenantContextHolder.clear();
    }

    @Test
    void rollsBackBothNativeEventStoresWithTheBusinessTransaction() {
        final String id = UUID.randomUUID().toString();
        jdbc.execute("create table if not exists business_entry (id varchar primary key)");
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            jdbc.update("insert into business_entry values (?)", id);
            events.publishEvent(new LocalEvent(id));
            outbox.schedule(new ExternalEvent(id), id);
            status.setRollbackOnly();
        });
        assertThat(jdbc.queryForObject("select count(*) from business_entry where id=?", Integer.class, id)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from event_test.outbox_record where record_key=?", Integer.class, id))
                .isZero();
        assertThat(jdbc.queryForObject("select count(*) from event_test.event_publication where serialized_event like ?",
                Integer.class, "%" + id + "%")).isZero();
    }

    @Test
    void writesOutsideTheTenantSchemaAndRestoresOriginalContextOnBothRetries() {
        final String id = UUID.randomUUID().toString();
        jdbc.execute("create schema if not exists tenant_a");
        TenantContextHolder.setTenantId("tenant-a");
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            jdbc.execute("set schema tenant_a");
            events.publishEvent(new LocalEvent(id));
            outbox.schedule(new ExternalEvent(id), id);
            jdbc.execute("set schema public");
        });
        clear();
        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            assertThat(jdbc.queryForObject("select status from event_test.outbox_record where record_key=?", String.class, id))
                    .isEqualTo("FAILED");
            assertThat(jdbc.queryForObject("select status from event_test.event_publication where serialized_event like ?",
                    String.class, "%" + id + "%")).isEqualTo("FAILED");
        });
        final String outboxId = jdbc.queryForObject(
                "select id from event_test.outbox_record where record_key=?", String.class, id);
        final String publicationId = jdbc.queryForObject("select cast(id as varchar) from event_test.event_publication where serialized_event like ?",
                String.class, "%" + id + "%");
        assertThat(management.retry(EventKind.MODULITH, publicationId).get()).isTrue();
        assertThat(management.retry(EventKind.OUTBOX, outboxId).get()).isTrue();
        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            assertThat(jdbc.queryForObject("select status from event_test.outbox_record where id=?", String.class, outboxId))
                    .isEqualTo("COMPLETED");
            assertThat(jdbc.queryForObject("""
                    select status from event_test.event_publication_archive where cast(id as varchar)=?
                    """,
                    String.class, publicationId)).isEqualTo("COMPLETED");
            assertThat(jdbc.queryForObject("select count(*) from event_test.event_publication where cast(id as varchar)=?",
                    Integer.class, publicationId)).isZero();
        });
        final var completed = new EventPageQuery("MODULITH", "COMPLETED", publicationId, null, null, 1, 20);
        assertThat(management.page(completed).getData().getPageData())
                .extracting(EventRecordVO::id).containsExactly(publicationId);
        assertThat(management.countByStatus(completed)).containsEntry("COMPLETED", 1L);
        assertThat(management.getDetail(EventKind.MODULITH, publicationId).get().payload()).contains(id);
        assertThat(handlers.getObservations().stream().filter(value -> value.id().equals(id)).toList())
                .hasSize(5).allSatisfy(value -> assertThat(value.tenant()).isEqualTo("tenant-a"));
        assertThat(jdbc.queryForObject("""
                select count(*) from information_schema.tables where table_schema in ('PUBLIC','TENANT_A')
                  and table_name in ('EVENT_PUBLICATION','OUTBOX_RECORD')
                """, Integer.class)).isZero();
        assertThat(management.retry(EventKind.OUTBOX, outboxId).getLeft()).isEqualTo("仅允许重试失败记录");
        assertThat(TenantContextHolder.getTenantId()).isNull();
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @EnableAsync
    static class Application {
        @Bean
        Handlers handlers() {
            return new Handlers();
        }
    }

    static class Handlers {
        private final List<Observation> observations = new CopyOnWriteArrayList<>();

        public List<Observation> getObservations() {
            return List.copyOf(observations);
        }

        @ApplicationModuleListener
        public void local(LocalEvent event) {
            observe(event.id(), "local");
        }

        @OutboxHandler
        public void external(ExternalEvent event) {
            observe(event.id(), "outbox");
        }

        private void observe(String id, String kind) {
            observations.add(new Observation(id, kind, TenantContextHolder.getTenantId()));
            if (observations.stream().filter(value -> value.id().equals(id) && value.kind().equals(kind)).count()
                    <= (kind.equals("outbox") ? 2 : 1)) {
                throw new IllegalStateException("first delivery fails");
            }
        }
    }

    /**
     * 本地测试事件。
     *
     * @param id 测试编号
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    public record LocalEvent(String id) {
    }

    /**
     * Outbox 测试事件。
     *
     * @param id 测试编号
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    public record ExternalEvent(String id) {
    }

    record Observation(String id, String kind, String tenant) {
    }
}
