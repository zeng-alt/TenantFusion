package com.github.zeng.alt.event.jdbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 固定 schema 的筛选、分页和隔离回归。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class JdbcEventRepositoryTest {
    private JdbcTemplate jdbc;
    private JdbcEventRepository repository;

    @BeforeEach
    void prepare() throws Exception {
        final var source = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        final var properties = new EventStoreProperties();
        properties.setSchema("event_admin");
        new EventStorageMigration(source, properties, new DefaultResourceLoader(), false).afterPropertiesSet();
        jdbc = new JdbcTemplate(source);
        repository = new JdbcEventRepository(jdbc, properties);
        jdbc.update("""
                insert into event_admin.event_publication
                  (id,event_type,listener_id,publication_date,serialized_event,status,completion_attempts)
                values (?,'OrderCreated','order-listener',?,'{}','FAILED',2)
                """, UUID.randomUUID(), java.sql.Timestamp.from(Instant.parse("2026-11-01T00:00:00Z")));
        jdbc.update("""
                insert into event_admin.outbox_record
                  (id,status,record_key,record_type,payload,context,created_at,failure_count,next_retry_at,partition_no,handler_id)
                values ('outbox-1','NEW','order%1','OrderCreated','{}','{}',?,0,current_timestamp,0,'handler')
                """, java.sql.Timestamp.from(Instant.parse("2026-11-02T00:00:00Z")));
    }

    @Test
    void pagesBothKindsInStableDescendingOrderAndCountsAllMatches() {
        final var page = repository.page(new EventPageQuery("", "", "", null, null, 1, 1));
        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getSize()).isEqualTo(1);
        assertThat(page.getNumber()).isZero();
        assertThat(page.getContent()).extracting(EventRecordVO::id).containsExactly("outbox-1");
        assertThat(repository.countByStatus(new EventPageQuery("", "NEW", "", null, null, 1, 1)))
                .containsEntry("NEW", 1L).containsEntry("FAILED", 1L);
        assertThat(repository.page(new EventPageQuery("", "", "", null, null, 2, 1)).getContent())
                .extracting(EventRecordVO::kind).containsExactly(EventKind.MODULITH);
    }

    @Test
    void filtersBeforePagingAndTreatsWildcardsAsLiteralText() {
        assertThat(repository.page(new EventPageQuery("OUTBOX", "NEW", "%", null, null, 1, 20))
                .getTotalElements()).isEqualTo(1);
        assertThat(repository.page(new EventPageQuery("MODULITH", "COMPLETED", "", null, null, 1, 20))
                .getTotalElements()).isZero();
        assertThat(repository.page(new EventPageQuery("", "", "", Instant.parse("2026-11-02T00:00:00Z"), null, 1, 20))
                .getContent()).extracting(EventRecordVO::id).containsExactly("outbox-1");
    }

    @Test
    void detailsAreBoundToTheirRecordKindAndConfiguredSchema() {
        assertThat(repository.getDetail(EventKind.OUTBOX, "outbox-1").get().payload()).isEqualTo("{}");
        assertThat(repository.getDetail(EventKind.MODULITH, "outbox-1")).isEmpty();
        final var other = new EventStoreProperties();
        other.setSchema("event_workflow");
        final var source = jdbc.getDataSource();
        org.assertj.core.api.Assertions.assertThatCode(() ->
                new EventStorageMigration(source, other, new DefaultResourceLoader(), false).afterPropertiesSet())
                .doesNotThrowAnyException();
        assertThat(new JdbcEventRepository(jdbc, other)
                .page(new EventPageQuery("", "", "", null, null, 1, 20)).getTotalElements()).isZero();
    }
}
