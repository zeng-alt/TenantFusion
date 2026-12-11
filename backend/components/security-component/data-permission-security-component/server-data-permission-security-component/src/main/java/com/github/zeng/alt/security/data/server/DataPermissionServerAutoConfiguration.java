package com.github.zeng.alt.security.data.server;

import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.security.ServiceCallRule;
import com.github.zeng.alt.feign.security.ServiceCallRulesCustomizer;
import com.github.zeng.alt.security.data.remote.dto.DataPermissionDefinitionsCmd;
import com.github.zeng.alt.security.data.remote.dto.DataPermissionQueryDto;
import com.github.zeng.alt.security.data.remote.DataPermissionRemoteApi;
import com.github.zeng.alt.security.data.remote.dto.DataPermissionScopeDto;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

/**
 * 装配数据权限传输层，权威计算及持久化由宿主提供。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = "security.data-permission.server", name = "enabled", havingValue = "true")
@RegisterReflectionForBinding({DataPermissionQueryDto.class, DataPermissionScopeDto.class, DataPermissionDefinitionsCmd.class})
public class DataPermissionServerAutoConfiguration {
    @Bean
    DataPermissionInternalController dataPermissionInternalController(
            DataPermissionAuthority authority, DataPermissionDefinitionStore definitions
    ) {
        return new DataPermissionInternalController(authority, definitions);
    }

    @Bean
    ServiceCallRulesCustomizer dataPermissionServiceRules() {
        final var paths = PathPatternRequestMatcher.withDefaults();
        return rules -> {
            rules.add(ServiceCallRule.userDelegation(paths.matcher(HttpMethod.GET, DataPermissionRemoteApi.RESOLVE_PATH)));
            rules.add(new ServiceCallRule(paths.matcher(HttpMethod.PUT, DataPermissionRemoteApi.DEFINITIONS_PATH),
                    ServiceCallMode.SERVICE));
        };
    }
}
