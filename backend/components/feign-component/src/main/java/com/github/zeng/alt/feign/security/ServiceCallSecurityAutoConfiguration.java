package com.github.zeng.alt.feign.security;

import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.api.ServiceCallProperties;
import com.github.zeng.alt.feign.api.ServiceCredentialTemplate;
import com.github.zeng.alt.security.api.AuthorizationConstraint;
import com.github.zeng.alt.security.core.web.SecurityBuilderCustomizer;
import com.github.zeng.alt.storage.StorageTemplate;
import java.time.Clock;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ImportRuntimeHints;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.LogoutFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.util.Assert;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.databind.ObjectMapper;

/**
 * 将公共内部调用认证接入宿主安全链，不创建白名单或替换宿主 SecurityFilterChain。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@AutoConfiguration(afterName = "com.github.zeng.alt.storage.StorageAutoConfiguration",
        beforeName = "com.github.zeng.alt.security.core.web.config.WebSecurityAutoConfiguration")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = "feign.service", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(ServiceCallProperties.class)
@ImportRuntimeHints(ServiceCallRuntimeHints.class)
public class ServiceCallSecurityAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean(ServiceCallPolicy.class)
    public ServiceCallPolicy serviceCallPolicy(
            ServiceCallProperties properties,
            ObjectProvider<ServiceCallRulesCustomizer> customizers,
            ObjectProvider<RequestMappingHandlerMapping> mappings
    ) {
        Assert.isTrue(properties.getTicketTtl().isPositive(), "feign.service.ticket-ttl must be positive");
        final var rules = new ServiceCallRules();
        customizers.orderedStream().forEach(customizer -> customizer.customize(rules));
        properties.getRules().forEach(rule -> rules.add(new ServiceCallRule(PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.valueOf(rule.getMethod()), rule.getPath()), rule.getMode(), rule.getScope())));
        return new ServiceCallPolicy(rules.build(), mappings);
    }

    @Bean
    @ConditionalOnBean(StorageTemplate.class)
    @ConditionalOnMissingBean(UserTicketService.class)
    public StorageUserTicketTemplate storageUserTicketTemplate(
            ServiceCallProperties properties,
            StorageTemplate storage,
            ObjectProvider<ObjectMapper> mappers
    ) {
        return new StorageUserTicketTemplate(properties, storage, mappers.getIfAvailable(ObjectMapper::new), Clock.systemUTC());
    }

    @Bean
    @ConditionalOnMissingBean(ServiceCallAuthorizationManager.class)
    public ServiceCallAuthorizationManager serviceCallAuthorizationManager(ServiceCallPolicy policy) {
        return new ServiceCallAuthorizationManager(policy);
    }

    @Bean
    @ConditionalOnBean(StorageTemplate.class)
    @ConditionalOnMissingBean(ServiceCredentialTemplate.class)
    public StorageServiceCredentialTemplate serviceCredentialTemplate(StorageTemplate storage, ObjectProvider<ObjectMapper> mappers) {
        return new StorageServiceCredentialTemplate(storage, mappers.getIfAvailable(ObjectMapper::new));
    }

    @Bean
    @ConditionalOnMissingBean(ServiceCallAuthenticationResolver.class)
    public ServiceCallAuthenticationResolver serviceCallAuthenticationResolver(
            ServiceCredentialTemplate credentials,
            ServiceCallPolicy policy,
            ObjectProvider<UserTicketService> tickets,
            Environment environment
    ) {
        return new ServiceCallAuthenticationResolver(credentials, policy, tickets, environment);
    }

    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    @ConditionalOnMissingBean(name = "serviceCallSecurityCustomizer")
    public SecurityBuilderCustomizer serviceCallSecurityCustomizer(
            ServiceCallAuthenticationResolver resolver,
            ObjectProvider<AuthenticationEntryPoint> entryPoints,
            ObjectProvider<AccessDeniedHandler> deniedHandlers
    ) {
        return http -> http.addFilterBefore(new ServiceCallAuthenticationFilter(resolver,
                entryPoints.getIfAvailable(() -> new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)),
                deniedHandlers.getIfAvailable(AccessDeniedHandlerImpl::new)), LogoutFilter.class);
    }

    @Bean
    public AuthorizationConstraint<RequestAuthorizationContext> serviceCallScopeConstraint(ServiceCallAuthorizationManager services) {
        return (authentication, context) -> new AuthorizationDecision(
                !(authentication.get() instanceof ServiceCallAuthentication call)
                || call.getMode() == ServiceCallMode.USER
                || services.authorize(authentication, context).isGranted());
    }
}
