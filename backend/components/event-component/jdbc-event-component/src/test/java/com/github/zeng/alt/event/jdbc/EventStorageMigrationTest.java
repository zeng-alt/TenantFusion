package com.github.zeng.alt.event.jdbc;

import io.namastack.outbox.OutboxProcessingScheduler;
import io.namastack.outbox.instance.OutboxInstanceRegistry;
import liquibase.change.core.SQLFileChange;
import liquibase.precondition.core.TableExistsPrecondition;
import org.junit.jupiter.api.Test;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.predicate.RuntimeHintsPredicates;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 服务级事件迁移回归。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class EventStorageMigrationTest {
    @Test
    void nativeImageAllowsOutboxPollingAndHeartbeat() {
        final var hints = new RuntimeHints();
        new EventJdbcRuntimeHints().registerHints(hints, getClass().getClassLoader());

        final var reflection = RuntimeHintsPredicates.reflection();
        assertThat(reflection.onMethodInvocation(OutboxProcessingScheduler.class, "process").test(hints)).isTrue();
        assertThat(reflection.onMethodInvocation(OutboxInstanceRegistry.class, "performHeartbeatAndCleanup")
                .test(hints)).isTrue();
    }

    @Test
    void nativeImageAllowsLiquibaseToBindSqlFilesAndLegacyTableSchema() {
        final var hints = new RuntimeHints();
        new EventJdbcRuntimeHints().registerHints(hints, getClass().getClassLoader());

        final var reflection = RuntimeHintsPredicates.reflection();
        assertThat(reflection.onMethodInvocation(SQLFileChange.class, "setRelativeToChangelogFile").test(hints)).isTrue();
        assertThat(reflection.onMethodInvocation(SQLFileChange.class, "setEncoding").test(hints)).isTrue();
        assertThat(reflection.onMethodInvocation(TableExistsPrecondition.class, "setSchemaName").test(hints)).isTrue();
    }

    @Test
    void preservesFailedOutboxRecordsAndRemovesLegacyCoordinationTables() throws Exception {
        final var source = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        final var previous = new EventStoreProperties();
        previous.setSchema("public");
        new EventStorageMigration(source, previous, new DefaultResourceLoader(), false).afterPropertiesSet();
        final var jdbc = new JdbcTemplate(source);
        jdbc.update("""
                insert into public.outbox_record
                  (id,status,record_key,record_type,payload,context,created_at,failure_count,
                   failure_reason,next_retry_at,partition_no,handler_id)
                values ('legacy','FAILED','business-key','Event','{}','{"request.tenantId":"t001"}',
                        current_timestamp,3,'handler failed',current_timestamp,7,'original-handler')
                """);
        final var properties = new EventStoreProperties();
        properties.setSchema("event_admin");
        properties.setMigrateLegacyTables(true);
        new EventStorageMigration(source, properties, new DefaultResourceLoader(), false).afterPropertiesSet();
        final var detail = new JdbcEventRepository(jdbc, properties).getDetail(EventKind.OUTBOX, "legacy").get();
        assertThat(detail.context()).contains("t001");
        assertThat(detail.failureReason()).isEqualTo("handler failed");
        assertThat(detail.record().status()).isEqualTo("FAILED");
        assertThat(detail.record().attempts()).isEqualTo(3);
        assertThat(detail.record().eventKey()).isEqualTo("business-key");
        assertThat(detail.record().handlerId()).isEqualTo("original-handler");
        assertThat(jdbc.queryForObject("select count(*) from information_schema.tables "
                + "where table_schema='PUBLIC' and table_name like 'OUTBOX_%'", Integer.class)).isZero();
    }

    @Test
    void appliesTheSamePrefixToAllOutboxTables() throws Exception {
        final var source = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        final var properties = new EventStoreProperties();
        properties.setSchema("event_grading");
        properties.setTablePrefix("grading_");
        new EventStorageMigration(source, properties, new DefaultResourceLoader(), false).afterPropertiesSet();
        final var jdbc = new JdbcTemplate(source);
        assertThat(jdbc.queryForList("""
                select table_name from information_schema.tables where table_schema='EVENT_GRADING'
                  and table_name like 'GRADING_%' order by table_name
                """, String.class)).containsExactly("GRADING_OUTBOX_INSTANCE", "GRADING_OUTBOX_PARTITION", "GRADING_OUTBOX_RECORD");
        assertThat(new JdbcEventRepository(jdbc, properties)
                .page(new EventPageQuery("OUTBOX", "", "", null, null, 1, 20)).getTotalElements()).isZero();
    }

    @Test
    void createsOnlyTheFixedSchemaAndCanRunAgain() throws Exception {
        final var source = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        final var jdbc = new JdbcTemplate(source);
        final var properties = new EventStoreProperties();
        properties.setSchema("event_admin");
        final var migration = new EventStorageMigration(source, properties, new DefaultResourceLoader(), false);
        migration.afterPropertiesSet();
        migration.afterPropertiesSet();
        assertThat(jdbc.queryForObject("select count(*) from event_admin.event_publication", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from event_admin.outbox_record", Integer.class)).isZero();
        assertThat(jdbc.queryForList("select table_name from information_schema.tables where table_schema = 'PUBLIC'"))
                .isEmpty();
    }

    @Test
    void migratesExistingPrimaryEventsWithoutLosingTheirContext() throws Exception {
        final var source = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        final var jdbc = new JdbcTemplate(source);
        jdbc.execute("""
                create table event_publication (id uuid primary key, completion_date timestamp with time zone,
                  event_type varchar, listener_id varchar, publication_date timestamp with time zone,
                  serialized_event clob, completion_attempts int, last_resubmission_date timestamp with time zone,
                  status varchar)
                """);
        jdbc.update("insert into event_publication values (?, null, 'Event', 'listener', current_timestamp, ?, 2, null, 'FAILED')",
                UUID.randomUUID(), "{\"context\":{\"request.tenantId\":\"tenant-a\"}}");
        final var properties = new EventStoreProperties();
        properties.setSchema("event_admin");
        properties.setMigrateLegacyTables(true);
        new EventStorageMigration(source, properties, new DefaultResourceLoader(), false).afterPropertiesSet();
        assertThat(jdbc.queryForObject("select serialized_event from event_admin.event_publication", String.class))
                .contains("tenant-a");
        assertThat(jdbc.queryForObject("select completion_attempts from event_admin.event_publication", Integer.class))
                .isEqualTo(2);
        assertThat(jdbc.queryForList("select table_name from information_schema.tables where table_schema='PUBLIC'"))
                .isEmpty();
    }

    @Test
    void archivesExistingCompletedPublicationsWhenArchiveModeIsEnabled() throws Exception {
        final var source = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        final var properties = new EventStoreProperties();
        properties.setSchema("event_workflow");
        final var resources = new DefaultResourceLoader();
        final var updateMigration = new EventStorageMigration(source, properties, resources, false);
        final var archiveMigration = new EventStorageMigration(source, properties, resources, true);
        updateMigration.afterPropertiesSet();

        final var jdbc = new JdbcTemplate(source);
        final UUID completedId = UUID.randomUUID();
        final UUID failedId = UUID.randomUUID();
        jdbc.update("""
                insert into event_workflow.event_publication
                  (id, completion_date, event_type, listener_id, publication_date, serialized_event,
                   completion_attempts, last_resubmission_date, status)
                values (?, current_timestamp, 'Event', 'listener', current_timestamp, '{"order":1}',
                        2, current_timestamp, 'COMPLETED'),
                       (?, null, 'Event', 'listener', current_timestamp, '{}', 1, null, 'FAILED')
                """, completedId, failedId);
        final String findPublication = """
                select id, completion_date, event_type, listener_id, publication_date, cast(serialized_event as varchar) as payload,
                       completion_attempts, last_resubmission_date, status from event_workflow.%s where id=?
                """;
        final var completed = jdbc.queryForMap(findPublication.formatted("event_publication"), completedId);
        updateMigration.afterPropertiesSet();
        assertThat(jdbc.queryForList("select id from event_workflow.event_publication", UUID.class))
                .containsExactlyInAnyOrder(completedId, failedId);

        archiveMigration.afterPropertiesSet();
        archiveMigration.afterPropertiesSet();
        assertThat(jdbc.queryForList("select id from event_workflow.event_publication", UUID.class))
                .containsExactly(failedId);
        assertThat(jdbc.queryForMap(findPublication.formatted("event_publication_archive"), completedId))
                .isEqualTo(completed);
    }
}
