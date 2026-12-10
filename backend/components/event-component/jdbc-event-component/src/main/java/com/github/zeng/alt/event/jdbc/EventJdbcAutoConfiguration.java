package com.github.zeng.alt.event.jdbc;

import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.event.context.EventContextTemplate;
import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.api.rest.PageEntity;
import com.github.zeng.alt.feign.security.ServiceCallRule;
import com.github.zeng.alt.feign.security.ServiceCallRulesCustomizer;
import com.github.zeng.alt.feign.security.ServiceCallAuthentication;
import com.github.zeng.alt.security.api.AuthorizationConstraint;
import io.namastack.outbox.OutboxRecordRepository;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ImportRuntimeHints;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ResourceLoader;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.events.FailedEventPublications;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.util.Assert;

import javax.sql.DataSource;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/**
 * 固定 schema 的 JDBC 存储与管理装配，业务事件仍保留原租户上下文。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@AutoConfiguration(afterName = "org.springframework.boot.liquibase.autoconfigure.LiquibaseAutoConfiguration",
        beforeName = {"io.namastack.outbox.config.JdbcOutboxAutoConfiguration",
                "org.springframework.modulith.events.jdbc.JdbcEventPublicationAutoConfiguration"})
@EnableConfigurationProperties(EventStoreProperties.class)
@ImportRuntimeHints(EventJdbcRuntimeHints.class)
@RegisterReflectionForBinding({EventSourceVO.class, EventPageQuery.class, PageRestResponse.class, PageEntity.class,
        EventRecordVO.class, EventDetailVO.class, EventKind.class})
public class EventJdbcAutoConfiguration {
    @Bean
    public EventStorageMigration eventStorageMigration(
            @Qualifier("dataSource") DataSource source, EventStoreProperties properties,
            ResourceLoader resources, Environment environment
    ) {
        Assert.state(properties.getSchema().equals(environment.getProperty("spring.modulith.events.jdbc.schema")),
                "spring.modulith.events.jdbc.schema 必须引用 alt.event.store.schema");
        Assert.state(properties.getSchema().equals(environment.getProperty("namastack.outbox.jdbc.schema-name")),
                "namastack.outbox.jdbc.schema-name 必须引用 alt.event.store.schema");
        Assert.state(properties.getTablePrefix().equals(
                environment.getProperty("namastack.outbox.jdbc.table-prefix", "")),
                "namastack.outbox.jdbc.table-prefix 必须引用 alt.event.store.table-prefix");
        final boolean archivePublications = "archive".equalsIgnoreCase(
                environment.getProperty("spring.modulith.events.completion-mode"));
        return new EventStorageMigration(source, properties, resources, archivePublications);
    }

    @Bean
    public static BeanFactoryPostProcessor eventStorageOrdering() {
        return factory -> {
            if (factory.containsBeanDefinition("liquibase")) {
                factory.getBeanDefinition("eventStorageMigration").setDependsOn("liquibase");
            }
            List.of("entityManagerFactory", "outboxJdbcClient", "jdbcEventPublicationRepository")
                .stream().filter(factory::containsBeanDefinition).forEach(name -> {
                    final var definition = factory.getBeanDefinition(name);
                    definition.setDependsOn(Stream.concat(
                            Arrays.stream(definition.getDependsOn() == null
                                    ? new String[0] : definition.getDependsOn()),
                            Stream.of("eventStorageMigration")).distinct().toArray(String[]::new));
                });
        };
    }

    @Bean
    public JdbcEventRepository jdbcEventRepository(
            @Qualifier("dataSource") DataSource source, EventStoreProperties properties
    ) {
        return new JdbcEventRepository(new JdbcTemplate(source), properties);
    }

    @Bean
    public EventRetryService eventRetryService(
            JdbcEventRepository repository, FailedEventPublications publications, OutboxRecordRepository outbox
    ) {
        return new EventRetryService(repository, publications, outbox);
    }

    @Bean
    @ConditionalOnMissingBean
    public EventManagementService eventManagementService(
            JdbcEventRepository repository, EventRetryService retries,
            EventContextTemplate contexts, EventStoreProperties properties
    ) {
        return new EventManagementService(repository, retries, contexts, properties);
    }

    @Bean
    public EventSourceVO eventSource(EventStoreProperties properties, Environment environment) {
        return new EventSourceVO(environment.getRequiredProperty("spring.application.name"), properties.getSchema(),
                properties.getSchema() + ".event_publication",
                properties.getSchema() + "." + properties.getTablePrefix() + "outbox_record");
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    public EventManagementEndpoint eventManagementEndpoint(EventManagementService service, EventSourceVO source) {
        return new EventManagementEndpoint(service, source);
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    public ServiceCallRulesCustomizer eventServiceRules() {
        return rules -> {
            final var matchers = PathPatternRequestMatcher.withDefaults();
            rules.add(new ServiceCallRule(matchers.matcher(HttpMethod.GET, "/internal/events/source"),
                    ServiceCallMode.SERVICE));
            rules.add(new ServiceCallRule(matchers.matcher(HttpMethod.POST, "/internal/events/search"),
                    ServiceCallMode.SERVICE));
            rules.add(new ServiceCallRule(matchers.matcher(HttpMethod.POST, "/internal/events/statistics"),
                    ServiceCallMode.SERVICE));
            rules.add(new ServiceCallRule(matchers.matcher(HttpMethod.GET, "/internal/events/{kind}/{id}"),
                    ServiceCallMode.SERVICE));
            rules.add(new ServiceCallRule(matchers.matcher(HttpMethod.POST, "/internal/events/{kind}/{id}/retry"),
                    ServiceCallMode.SERVICE));
        };
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    public AuthorizationConstraint<RequestAuthorizationContext> eventInternalAccessConstraint() {
        final var internal = PathPatternRequestMatcher.withDefaults().matcher("/internal/events/**");
        return (authentication, context) -> new AuthorizationDecision(!internal.matches(context.getRequest())
                || authentication.get() instanceof ServiceCallAuthentication call
                && call.isAuthenticated() && call.getMode() == ServiceCallMode.SERVICE);
    }
}
