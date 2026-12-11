package com.github.zeng.alt.security.abac.client.cache;

import com.github.zeng.alt.storage.StorageAutoConfiguration;
import com.github.zeng.alt.storage.StorageTemplate;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.context.annotation.Bean;

import java.time.Duration;

/**
 * 装配由宿主应用提供数据库来源的 ABAC 权限缓存。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@AutoConfiguration(after = StorageAutoConfiguration.class)
@EnableConfigurationProperties(AbacAuthorizationCacheAutoConfiguration.Properties.class)
@RegisterReflectionForBinding({AbacAuthorizationCache.Definition.class, AbacAuthorizationCache.RoleGrants.class})
public class AbacAuthorizationCacheAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean
    AbacAuthorizationCache abacAuthorizationCache(StorageTemplate storage, Properties properties) {
        return new AbacAuthorizationCache(storage.opsForString(), properties.ttl());
    }

    /**
     * ABAC 定义和角色授权的缓存配置。
     *
     * @param ttl 缓存条目的有效期
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    @ConfigurationProperties("security.abac.authorization-cache")
    public record Properties(@DefaultValue("5m") Duration ttl) {
        public Properties {
            if (ttl.isZero() || ttl.isNegative()) {
                throw new IllegalArgumentException("ABAC 授权缓存有效期必须大于零");
            }
        }
    }
}
