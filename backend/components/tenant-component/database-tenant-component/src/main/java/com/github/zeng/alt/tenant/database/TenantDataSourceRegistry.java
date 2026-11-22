package com.github.zeng.alt.tenant.database;

import com.github.zeng.alt.tenant.api.TenantRoutingException;
import com.github.zeng.alt.tenant.api.TenantConnectionDto;
import com.github.zeng.alt.tenant.api.TenantDataSourceResolver;
import io.vavr.control.Option;
import com.github.zeng.alt.tenant.core.TenantProperties;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import lombok.extern.apachecommons.CommonsLog;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.util.StringUtils;

import javax.sql.DataSource;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 库级隔离的数据源注册表。
 * <p>
 * 按需懒加载：租户数很多时预热全部连接池会瞬间吃掉大量连接，因此首次用到才建，
 * 建好后常驻并在容器关闭时统一释放。连接池默认 {@code minimumIdle = 0}，
 * 空闲租户不占用真实连接。
 * <p>
 * 凭据来自 {@code alt.tenant.datasources.<key>} 配置（口令由环境变量注入），
 * <b>不从租户元数据表读取</b>——避免又在库里堆明文口令。
 *
 * @author zengJiaJun
 * @since 2026年09月03日
 * @version 1.0
 */
@CommonsLog
public class TenantDataSourceRegistry implements DisposableBean {

    private final TenantProperties properties;
    private final TenantDataSourceResolver resolver;
    private final Map<String, DataSource> dataSources = new ConcurrentHashMap<>();

    public TenantDataSourceRegistry(TenantProperties properties) {
        this(properties, key -> Option.none());
    }

    public TenantDataSourceRegistry(TenantProperties properties, TenantDataSourceResolver resolver) {
        this.properties = properties;
        this.resolver = resolver;
    }

    /**
     * 取（或首次创建）指定键的数据源。
     *
     * @param key 数据源键，即 {@code alt.tenant.datasources} 下的配置项名
     * @return 数据源
     * @throws TenantRoutingException 配置中不存在该键
     */
    public DataSource get(String key) {
        return dataSources.computeIfAbsent(key, this::create);
    }

    /**
     * 该键是否已配置，供启动期校验使用。
     *
     * @param key 数据源键
     * @return true 表示配置中存在
     */
    public boolean contains(String key) {
        return properties.getDatasources().containsKey(key) || resolver.resolve(key).isDefined();
    }

    @Override
    public void destroy() {
        dataSources.values().forEach(ds -> {
            if (ds instanceof HikariDataSource hikari) {
                hikari.close();
            }
        });
        dataSources.clear();
    }

    private DataSource create(String key) {
        final TenantConnectionDto config = resolver.resolve(key)
                .orElse(() -> Option.of(properties.getDatasources().get(key)).map(source -> new TenantConnectionDto(
                        source.getUrl(), source.getUsername(), source.getPassword(), source.getDriverClassName()
                )))
                .getOrElseThrow(() -> new TenantRoutingException("租户数据源键 [" + key + "] 不存在"));
        if (!StringUtils.hasText(config.url())) {
            throw new TenantRoutingException("租户数据源 [" + key + "] 缺少 url");
        }
        HikariConfig hikariConfig = new HikariConfig();
        hikariConfig.setPoolName("tenant-" + key);
        hikariConfig.setJdbcUrl(config.url());
        hikariConfig.setUsername(config.username());
        hikariConfig.setPassword(config.password());
        if (StringUtils.hasText(config.driverClassName())) {
            hikariConfig.setDriverClassName(config.driverClassName());
        }
        Option.of(properties.getDatasources().get(key)).peek(source -> {
            hikariConfig.setSchema(source.getSchema());
            hikariConfig.setMaximumPoolSize(source.getMaximumPoolSize());
            hikariConfig.setMinimumIdle(source.getMinimumIdle());
        }).onEmpty(() -> {
            hikariConfig.setMaximumPoolSize(5);
            hikariConfig.setMinimumIdle(0);
        });
        log.info(org.springframework.core.log.LogMessage.format("创建租户数据源 [%s]", key));
        return new HikariDataSource(hikariConfig);
    }
}
