package com.github.zeng.alt.security.data.client;

import com.github.zeng.alt.security.data.remote.dto.DataPermissionDefinitionsCmd;
import com.github.zeng.alt.security.data.remote.dto.DataPermissionScopeDto;
import com.github.zeng.alt.security.data.DataPermissionTemplate;
import com.github.zeng.alt.security.data.core.DataPermissionAutoConfiguration;
import com.github.zeng.alt.security.data.core.DataPermissionCustomizer;
import com.github.zeng.alt.security.data.core.DataPermissionProperties;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/**
 * 远程模式在本地范围解析装配之前安装 Feign 门面。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@AutoConfiguration(before = DataPermissionAutoConfiguration.class)
@ConditionalOnProperty(prefix = "security.data-permission.client", name = "source", havingValue = "remote")
@ConditionalOnMissingBean(DataPermissionTemplate.class)
@EnableFeignClients(clients = DataPermissionFeignClient.class)
@Import(DataPermissionDefinitionConfiguration.class)
@RegisterReflectionForBinding({DataPermissionDefinitionsCmd.class, DataPermissionScopeDto.class})
public class DataPermissionClientAutoConfiguration {
    @Bean
    DataPermissionTemplate feignDataPermissionTemplate(
            DataPermissionFeignClient client, DataPermissionProperties properties,
            ObjectProvider<DataPermissionCustomizer> customizers
    ) {
        customizers.orderedStream().forEach(customizer -> customizer.customize(properties));
        return new FeignDataPermissionTemplate(client);
    }
}
