package com.github.zeng.alt.admin;

import com.github.zeng.alt.admin.domain.command.AbacPolicyCmd;
import com.github.zeng.alt.admin.domain.command.handler.AbacPolicyCommandHandler;
import com.github.zeng.alt.admin.domain.command.handler.DataPermissionRuleCommandHandler;
import com.github.zeng.alt.admin.domain.command.handler.UserCommandHandler;
import com.github.zeng.alt.admin.domain.command.handler.UserRoleCommandHandler;
import com.github.zeng.alt.admin.domain.event.AbacRoleGrantsChangedEvent;
import com.github.zeng.alt.admin.domain.model.aggregate.AbacPolicyRule;
import com.github.zeng.alt.admin.domain.model.entity.AbacRoleGrant;
import com.github.zeng.alt.admin.domain.model.aggregate.DataPermissionRule;
import com.github.zeng.alt.admin.domain.model.aggregate.UserAccount;
import com.github.zeng.alt.admin.domain.model.value.AbacPolicyOrder;
import com.github.zeng.alt.admin.domain.port.query.AbacWorkbenchRepository;
import com.github.zeng.alt.admin.domain.port.query.UserQueryRepository;
import com.github.zeng.alt.admin.domain.port.repository.DataPermissionRuleRepository;
import com.github.zeng.alt.admin.domain.port.repository.UserAccountRepository;
import com.github.zeng.alt.admin.domain.port.security.UserResourceResolver;
import com.github.zeng.alt.admin.domain.service.AbacPolicyWriteService;
import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionEntity;
import com.github.zeng.alt.admin.infrastructure.entity.PolicyRule;
import com.github.zeng.alt.admin.infrastructure.entity.User;
import com.github.zeng.alt.admin.infrastructure.repository.JpaDataPermissionRuleRepository;
import com.github.zeng.alt.admin.infrastructure.repository.JpaUserAccountRepository;
import com.github.zeng.alt.admin.infrastructure.repository.JpaUserQueryRepository;
import com.github.zeng.alt.admin.infrastructure.security.JpaAbacWorkbenchRepository;
import com.github.zeng.alt.admin.infrastructure.security.JpaAbacPolicyRuleRepository;
import com.github.zeng.alt.admin.interfaces.rest.AbacController;
import com.github.zeng.alt.admin.query.api.AbacWorkbenchQueryService;
import com.github.zeng.alt.admin.query.service.AbacWorkbenchQueryServiceImpl;
import com.github.zeng.alt.admin.query.service.DataPermissionQueryServiceImpl;
import com.github.zeng.alt.admin.query.service.UserQueryServiceImpl;
import jakarta.persistence.Entity;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.core.NamedInterfaces;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证 Admin 的 Spring Modulith 接口和依赖方向。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class AdminModuleStructureTest {
    private final ApplicationModules modules = ApplicationModules.of(AdminApplication.class);

    @Test
    void exposesDomainContractsWithoutDependingOnOtherAdminModules() {
        final var domain = modules.getModuleByName("domain").orElseThrow();
        final NamedInterfaces interfaces = domain.getNamedInterfaces();
        Map.of(
                "command", AbacPolicyCmd.class,
                "handler", AbacPolicyCommandHandler.class,
                "event", AbacRoleGrantsChangedEvent.class,
                "aggregate", UserAccount.class,
                "entity", AbacRoleGrant.class,
                "value", AbacPolicyOrder.class,
                "query", AbacWorkbenchRepository.class,
                "repository", UserAccountRepository.class,
                "security", UserResourceResolver.class
        )
                .forEach((name, type) -> assertThat(interfaces.getByName(name).orElseThrow().contains(type)).isTrue());
        final var aggregates = interfaces.getByName("aggregate").orElseThrow();
        assertThat(aggregates.contains(AbacPolicyRule.class)).isTrue();
        assertThat(aggregates.contains(DataPermissionRule.class)).isTrue();

        assertThat(domain.getDirectDependencies(modules).isEmpty()).isTrue();
        domain.verifyDependencies(modules);
    }

    @Test
    void wiresAdaptersAndQueryServicesThroughDomainContracts() {
        assertThat(modules.getModuleByType(AbacController.class)).isEqualTo(modules.getModuleByName("interfaces"));
        assertThat(modules.getModuleByType(AbacWorkbenchQueryService.class)).isEqualTo(modules.getModuleByName("query"));
        final var infrastructure = modules.getModuleByType(JpaAbacWorkbenchRepository.class).orElseThrow();
        final var service = modules.getModuleByType(AbacWorkbenchQueryServiceImpl.class).orElseThrow();
        assertThat(infrastructure.getIdentifier().toString()).isEqualTo("infrastructure");
        assertThat(service.getIdentifier().toString()).isEqualTo("query.service");
        assertThat(service.getDirectDependencies(modules).stream()
                .filter(dependency -> dependency.getSourceType().getSimpleName().startsWith("Abac"))
                .map(dependency -> dependency.getTargetModule().getIdentifier().toString()))
                .contains("domain")
                .containsOnly("domain", "query");
    }

    @Test
    void userQueriesUseTheDomainPort() {
        final var portModule = modules.getModuleByType(UserQueryRepository.class).orElseThrow();
        assertThat(portModule.getNamedInterfaces().getByName("query").orElseThrow().contains(UserQueryRepository.class))
                .isTrue();
        final var infrastructure = modules.getModuleByType(JpaUserQueryRepository.class).orElseThrow();
        assertThat(infrastructure.getDirectDependencies(modules).uniqueModules()
                .map(module -> module.getIdentifier().toString())).containsOnly("domain");
        final var service = modules.getModuleByType(UserQueryServiceImpl.class).orElseThrow();
        assertThat(service.getDirectDependencies(modules).stream()
                .filter(dependency -> dependency.getSourceType().isEquivalentTo(UserQueryServiceImpl.class))
                .map(dependency -> dependency.getTargetModule().getIdentifier().toString()))
                .contains("domain")
                .containsOnly("domain", "query");
    }

    @Test
    void separatesDataPermissionDomainRulesFromJpaAndQueries() {
        final var domain = modules.getModuleByName("domain");
        assertThat(modules.getModuleByType(DataPermissionRule.class)).isEqualTo(domain);
        assertThat(modules.getModuleByType(DataPermissionRuleCommandHandler.class)).isEqualTo(domain);
        assertThat(modules.getModuleByType(DataPermissionRuleRepository.class)).isEqualTo(domain);
        assertThat(modules.getModuleByType(JpaDataPermissionRuleRepository.class))
                .isEqualTo(modules.getModuleByName("infrastructure"));
        assertThat(modules.getModuleByType(DataPermissionQueryServiceImpl.class))
                .isEqualTo(modules.getModuleByName("query.service"));
        assertThat(DataPermissionRule.class.getAnnotation(Entity.class)).isNull();
        assertThat(DataPermissionEntity.class.getAnnotation(Entity.class)).isNotNull();
    }

    @Test
    void separatesAbacPolicyDomainRulesFromJpa() {
        final var domain = modules.getModuleByName("domain");
        assertThat(modules.getModuleByType(AbacPolicyWriteService.class)).isEqualTo(domain);
        assertThat(modules.getModuleByType(AbacPolicyRule.class)).isEqualTo(domain);
        assertThat(modules.getModuleByType(JpaAbacPolicyRuleRepository.class))
                .isEqualTo(modules.getModuleByName("infrastructure"));
        assertThat(AbacPolicyRule.class.getAnnotation(Entity.class)).isNull();
        assertThat(PolicyRule.class.getAnnotation(Entity.class)).isNotNull();
    }

    @Test
    void separatesUserCommandsAndAccountStorageFromTheQueryService() {
        final var domain = modules.getModuleByName("domain");
        assertThat(modules.getModuleByType(UserCommandHandler.class)).isEqualTo(domain);
        assertThat(modules.getModuleByType(UserRoleCommandHandler.class)).isEqualTo(domain);
        assertThat(modules.getModuleByType(UserAccountRepository.class)).isEqualTo(domain);
        assertThat(modules.getModuleByType(JpaUserAccountRepository.class))
                .isEqualTo(modules.getModuleByName("infrastructure"));
        assertThat(UserAccount.class.getAnnotation(Entity.class)).isNull();
        assertThat(User.class.getAnnotation(Entity.class)).isNotNull();
    }

    @Test
    void verifiesAllAdminModules() {
        modules.verify();
    }
}
