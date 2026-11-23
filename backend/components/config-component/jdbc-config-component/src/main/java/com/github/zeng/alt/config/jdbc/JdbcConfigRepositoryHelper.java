package com.github.zeng.alt.config.jdbc;

import com.github.zeng.alt.config.ConfigException;
import io.vavr.control.Option;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.AuditorAware;
import org.springframework.jdbc.core.namedparam.BeanPropertySqlParameterSource;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;

/**
 * JDBC 结果边界和生成主键处理。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
final class JdbcConfigRepositoryHelper {
    private final JdbcClient jdbc;
    private final AuditorAware<String> auditor;

    <T> Option<T> get(String sql, Map<String, ?> parameters, Class<T> type) {
        return Option.ofOptional(jdbc.sql(sql).params(parameters).query(type).optional());
    }

    <T> List<T> list(String sql, Map<String, ?> parameters, Class<T> type) {
        return List.copyOf(jdbc.sql(sql).params(parameters).query(type).list());
    }

    long create(String sql, Object model, String keyColumn) {
        final var keys = new GeneratedKeyHolder();
        jdbc.sql(sql).paramSource(auditParameters(model)).update(keys, keyColumn);
        return Option.of(keys.getKey()).map(Number::longValue)
                .getOrElseThrow(() -> new ConfigException("存储未返回生成的主键: " + keyColumn));
    }

    int update(String sql, Object model) {
        return jdbc.sql(sql).paramSource(auditParameters(model)).update();
    }

    private MapSqlParameterSource auditParameters(Object model) {
        final var source = new BeanPropertySqlParameterSource(model);
        final var parameters = new MapSqlParameterSource();
        Arrays.stream(source.getReadablePropertyNames())
                .forEach(name -> parameters.addValue(name, source.getValue(name)));
        final String operator = Option.ofOptional(auditor.getCurrentAuditor()).getOrElse("system");
        return parameters.addValue("createdBy", operator).addValue("lastModifiedBy", operator);
    }
}
