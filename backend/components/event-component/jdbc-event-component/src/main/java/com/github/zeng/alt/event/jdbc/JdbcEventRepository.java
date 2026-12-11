package com.github.zeng.alt.event.jdbc;

import com.github.zeng.alt.api.rest.PageQuery;
import io.vavr.control.Option;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.util.StringUtils;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 仅查询配置确定的固定 schema，分页与筛选在数据库内完成。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public class JdbcEventRepository {
    private static final RowMapper<EventRecordVO> RECORD_MAPPER = (row, number) -> new EventRecordVO(
            EventKind.valueOf(row.getString("kind")), row.getString("id"), row.getString("status"),
            row.getString("event_type"), row.getString("handler_id"), row.getString("event_key"),
            instant(row, "created_at"), instant(row, "completed_at"), row.getInt("attempts"),
            instant(row, "next_retry_at"));
    private final NamedParameterJdbcTemplate jdbc;
    private final String publications;
    private final String publicationArchive;
    private final String outbox;

    public JdbcEventRepository(JdbcTemplate jdbc, EventStoreProperties properties) {
        this.jdbc = new NamedParameterJdbcTemplate(jdbc);
        this.publications = properties.getSchema() + ".event_publication";
        this.publicationArchive = properties.getSchema() + ".event_publication_archive";
        this.outbox = properties.getSchema() + "." + properties.getTablePrefix() + "outbox_record";
    }

    public Page<EventRecordVO> page(EventPageQuery query) {
        final var pageable = PageRequest.of(PageQuery.pageIndex(query.pageNo()), query.pageSize());
        final var parameters = new MapSqlParameterSource();
        final String condition = conditions(query, parameters);
        final String base = " from (" + records(false) + ") events where " + condition;
        final String filtered = base + (StringUtils.hasText(query.status()) ? " and status = :status" : "");
        parameters.addValue("status", query.status());
        final long total = jdbc.queryForObject("select count(*)" + filtered, parameters, Long.class);
        parameters.addValue("limit", pageable.getPageSize()).addValue("offset", pageable.getOffset());
        return new PageImpl<>(jdbc.query("select *" + filtered
                + " order by created_at desc, kind, id desc limit :limit offset :offset", parameters, RECORD_MAPPER),
                pageable, total);
    }

    public Map<String, Long> countByStatus(EventPageQuery query) {
        final var parameters = new MapSqlParameterSource();
        final String condition = conditions(query, parameters);
        final Map<String, Long> counts = new LinkedHashMap<>();
        jdbc.query("select status, count(*) as total from (" + records(false) + ") events where "
                        + condition + " group by status", parameters,
                row -> { counts.put(row.getString("status"), row.getLong("total")); });
        return Map.copyOf(counts);
    }

    public Option<EventDetailVO> getDetail(EventKind kind, String id) {
        final var parameters = new MapSqlParameterSource("id", id).addValue("kind", kind.name());
        return Option.ofOptional(jdbc.query("select * from (" + records(true)
                        + ") events where kind = :kind and id = :id", parameters,
                (row, number) -> new EventDetailVO(RECORD_MAPPER.mapRow(row, number), row.getString("payload"),
                        Option.of(row.getString("context")).getOrElse(""),
                        Option.of(row.getString("failure_reason")).getOrElse("")))
                .stream().findFirst());
    }

    private String records(boolean includeDetails) {
        final String publicationDetails = includeDetails
                ? ", serialized_event as payload, '' as context, '' as failure_reason" : "";
        final String outboxDetails = includeDetails ? ", payload, context, failure_reason" : "";
        return publicationRecords(publications, publicationDetails) + "union all\n"
                + publicationRecords(publicationArchive, publicationDetails) + "union all\n"
                + """
                select 'OUTBOX', id, status, record_type, handler_id, record_key,
                       created_at, completed_at, failure_count, next_retry_at%s
                  from %s
                """.formatted(outboxDetails, outbox);
    }

    private String publicationRecords(String table, String details) {
        return """
                select 'MODULITH' as kind, cast(id as varchar(255)) as id,
                       coalesce(status, case when completion_date is null
                           then 'PUBLISHED' else 'COMPLETED' end) as status,
                       event_type, listener_id as handler_id, '' as event_key, publication_date as created_at,
                       completion_date as completed_at, completion_attempts as attempts,
                       cast(null as timestamp with time zone) as next_retry_at%s
                  from %s
                """.formatted(details, table);
    }

    private String conditions(EventPageQuery query, MapSqlParameterSource parameters) {
        final var condition = new StringBuilder("1 = 1");
        if (StringUtils.hasText(query.kind())) {
            condition.append(" and kind = :kind");
            parameters.addValue("kind", query.kind());
        }
        if (StringUtils.hasText(query.keyword())) {
            condition.append("""
                     and (lower(event_type) like :keyword escape '!' or lower(handler_id) like :keyword escape '!'
                          or lower(event_key) like :keyword escape '!' or lower(id) like :keyword escape '!')
                    """);
            parameters.addValue("keyword", "%" + query.keyword().toLowerCase(java.util.Locale.ROOT)
                    .replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%");
        }
        if (query.from() != null) {
            condition.append(" and created_at >= :from");
            parameters.addValue("from", Timestamp.from(query.from()));
        }
        if (query.to() != null) {
            condition.append(" and created_at < :to");
            parameters.addValue("to", Timestamp.from(query.to()));
        }
        return condition.toString();
    }

    private static Instant instant(ResultSet row, String column) throws SQLException {
        final Timestamp timestamp = row.getTimestamp(column);
        return timestamp == null ? null : timestamp.toInstant();
    }
}
