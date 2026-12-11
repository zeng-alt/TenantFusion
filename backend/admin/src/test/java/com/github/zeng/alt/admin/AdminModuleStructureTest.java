package com.github.zeng.alt.admin;

import com.github.zeng.alt.admin.domain.command.AbacPolicyCommandService;
import com.github.zeng.alt.admin.domain.event.AbacRoleGrantsChangedEvent;
import com.github.zeng.alt.admin.domain.model.AbacRoleGrant;
import com.github.zeng.alt.admin.domain.port.AbacWorkbenchRepository;
import com.github.zeng.alt.admin.domain.port.UserQueryRepository;
import com.github.zeng.alt.admin.infrastructure.repository.JpaUserQueryRepository;
import com.github.zeng.alt.admin.infrastructure.security.JpaAbacWorkbenchRepository;
import com.github.zeng.alt.admin.interfaces.rest.AbacController;
import com.github.zeng.alt.admin.query.api.AbacWorkbenchQueryService;
import com.github.zeng.alt.admin.query.service.AbacWorkbenchQueryServiceImpl;
import com.github.zeng.alt.admin.query.service.UserQueryServiceImpl;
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
        Map.of("command", AbacPolicyCommandService.class, "event", AbacRoleGrantsChangedEvent.class,
                "model", AbacRoleGrant.class, "port", AbacWorkbenchRepository.class)
                .forEach((name, type) -> assertThat(interfaces.getByName(name).orElseThrow().contains(type)).isTrue());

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
        assertThat(portModule.getNamedInterfaces().getByName("port").orElseThrow().contains(UserQueryRepository.class))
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
    void verifiesAllAdminModules() {
        modules.verify();
    }
}
