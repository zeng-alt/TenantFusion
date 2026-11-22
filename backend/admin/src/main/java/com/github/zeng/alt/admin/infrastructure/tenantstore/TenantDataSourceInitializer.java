package com.github.zeng.alt.admin.infrastructure.tenantstore;

import com.github.zeng.alt.admin.infrastructure.repository.TenantDataSourceRepository;
import com.github.zeng.alt.tenant.core.TenantProperties;
import io.vavr.control.Option;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.util.StringUtils;

/**
 * 将主连接和配置文件连接同步为可选择目录，并关联既有租户。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
public class TenantDataSourceInitializer implements InitializingBean {
    private final TenantDataSourceRepository repository;
    private final TenantProperties.DataSourceConfig primary;
    private final TenantProperties properties;

    @Override
    public void afterPropertiesSet() {
        saveBuiltin("primary", "主数据源", "PRIMARY", null, primary);
        properties.getDatasources().forEach((key, config) -> saveBuiltin(
                "cfg_" + UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)).toString().replace("-", ""),
                key, "CONFIG", key, config
        ));
    }

    private void saveBuiltin(
            String id, String name, String origin, String key, TenantProperties.DataSourceConfig config
    ) {
        if (!StringUtils.hasText(config.getUrl())) {
            return;
        }
        if (!config.getUrl().startsWith("jdbc:postgresql:") && !config.getUrl().startsWith("jdbc:h2:")) {
            return;
        }
        final String type = config.getUrl().startsWith("jdbc:postgresql:") ? "PG" : "H2";
        repository.saveBuiltin(new TenantDataSourceDto(
                id,
                name,
                type,
                config.getUrl(),
                Option.of(config.getUsername()).getOrElse(""),
                "",
                StringUtils.hasText(config.getPassword()),
                origin,
                key,
                TenantJdbcHelper.getDatabase(config.getUrl()),
                "builtin",
                true,
                0
        ));
    }

}
