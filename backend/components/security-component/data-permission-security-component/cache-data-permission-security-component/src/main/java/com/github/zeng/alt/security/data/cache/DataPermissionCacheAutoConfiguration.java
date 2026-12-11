package com.github.zeng.alt.security.data.cache;

import com.github.zeng.alt.security.data.model.DataPermissionRule;
import com.github.zeng.alt.storage.StorageAutoConfiguration;
import com.github.zeng.alt.storage.StorageTemplate;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * 为调用方装配独立于业务数据库的数据权限缓存。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@AutoConfiguration(after = StorageAutoConfiguration.class)
@EnableConfigurationProperties(DataPermissionCacheProperties.class)
@RegisterReflectionForBinding({DataPermissionCache.Definition.class, DataPermissionCache.StoredDefinition.class,
        DataPermissionCache.StoredRules.class, DataPermissionRule.class})
public class DataPermissionCacheAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean
    DataPermissionCache dataPermissionCache(StorageTemplate storage, DataPermissionCacheProperties properties) {
        return new DataPermissionCache(storage.opsForString(), properties.ttl());
    }
}
