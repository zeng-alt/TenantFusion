package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.domain.event.TenantActivatedEvent;
import com.github.zeng.alt.admin.infrastructure.entity.AbacPermissionResource;
import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionResource;
import com.github.zeng.alt.admin.infrastructure.repository.BusinessPermissionRepository;
import com.github.zeng.alt.security.abac.AbacAuthorize;
import com.github.zeng.alt.security.data.annotation.DataPermission;
import com.github.zeng.alt.security.data.annotation.DataResource;
import com.github.zeng.alt.security.data.cache.DataPermissionCache;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import com.github.zeng.alt.tenant.api.TenantMetadataProvider;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.aot.generate.ClassNameGenerator;
import org.springframework.aot.generate.DefaultGenerationContext;
import org.springframework.aot.generate.GeneratedFiles;
import org.springframework.aot.generate.InMemoryGeneratedFiles;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.javapoet.ClassName;
import org.springframework.mock.env.MockEnvironment;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 验证注解清单生成、独立目录同步和停用未声明权限。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class SecurityOperationCatalogTest {
    @Test
    void rejectsMissingResourceAnnotationDuringAotProcessing() {
        final var beans = new DefaultListableBeanFactory();
        beans.registerBeanDefinition("invalid", new RootBeanDefinition(UnmappedQueries.class));
        final var processor = SecurityOperationCatalogConfiguration.securityOperationCatalogAotProcessor();
        assertThatIllegalArgumentException().isThrownBy(() -> processor.processAheadOfTime(beans))
                .withMessageContaining("@DataResource")
                .withMessageContaining(UnmappedDocument.class.getName());
    }

    @Test
    void generatesAnAotManifestFromBothAnnotations() throws Exception {
        final var files = new InMemoryGeneratedFiles();
        final var generation = new DefaultGenerationContext(
                new ClassNameGenerator(ClassName.get(SecurityOperationCatalogTest.class)), files);
        SecurityOperationCatalogConfiguration.securityOperationCatalogAotProcessor()
                .processAheadOfTime(beans()).applyTo(generation, null);
        assertThat(files.getGeneratedFileContent(GeneratedFiles.Kind.RESOURCE, SecurityOperationCatalogConfiguration.MANIFEST))
                .contains("document", "document:edit", "文档", "#list()", "#detail()", "#edit()")
                .doesNotContain("document:list", "document:detail")
                .doesNotContain("#unprotected()");
    }

    @Test
    void skipsFeignChildContextsWhenGeneratingTheApplicationManifest() {
        final var child = new DefaultListableBeanFactory(beans());
        child.registerBeanDefinition("documents", new RootBeanDefinition(Documents.class));
        assertThat(SecurityOperationCatalogConfiguration.securityOperationCatalogAotProcessor()
                .processAheadOfTime(child)).isNull();
    }

    @Test
    void copiesLocalAndRemoteDefinitionsAndRestoresTheRequestTenant() {
        final var repository = mock(BusinessPermissionRepository.class);
        final var catalog = new SecurityOperationCatalog(repository,
                new MockEnvironment().withProperty("spring.application.name", "admin"), mock(DataPermissionCache.class));
        final var store = new AdminDataPermissionDefinitionStore(catalog,
                new StaticListableBeanFactory().getBeanProvider(TenantMetadataProvider.class), mock(EntityManagerFactory.class));
        final var method = new AbacPermissionResource();
        method.setServiceId("admin");
        method.setCode("edit");
        method.setName("编辑文档");
        method.setMethodSignatures("Document#edit()");
        final var resource = new DataPermissionResource();
        resource.setServiceId("workflow");
        resource.setCode("instance");
        resource.setName("流程实例");
        resource.setResourceCode("instance");
        resource.setMethodSignatures("");
        when(repository.findByTenantByAndServiceIdAndResourceTypeAndEnabledTrueOrderByCode("master", "admin", "ABAC"))
                .thenReturn(List.of(method));
        when(repository.findByTenantByAndResourceTypeAndEnabledTrueOrderByServiceIdAscCodeAsc("master", "DATA"))
                .thenReturn(List.of(resource));

        TenantContextHolder.setTenantId("original");
        try {
            store.registerTenant(new TenantActivatedEvent("new"));
            assertThat(TenantContextHolder.getTenantId()).isEqualTo("original");
            verify(repository).save(org.mockito.ArgumentMatchers.argThat(item -> item instanceof AbacPermissionResource
                    && item.getTenantBy().equals("new") && item.getCode().equals("edit")));
            verify(repository).save(org.mockito.ArgumentMatchers.argThat(item -> item instanceof DataPermissionResource
                    && item.getTenantBy().equals("new") && item.getServiceId().equals("workflow")));
        } finally {
            TenantContextHolder.clear();
        }
    }

    @Test
    void syncsToTheCurrentTenantAndKeepsExistingPermissionIds() {
        final var permissions = mock(BusinessPermissionRepository.class);
        final var existing = new AbacPermissionResource();
        existing.setPermissionId(7L);
        existing.setResourceType("ABAC");
        existing.setCode("document:edit");
        existing.setServiceId("admin");
        final var retired = new DataPermissionResource();
        retired.setResourceType("DATA");
        retired.setCode("document:old");
        when(permissions.findByTenantByAndServiceId("tenant", "admin")).thenReturn(List.of(existing, retired));
        final var catalog = new SecurityOperationCatalog(permissions,
                new MockEnvironment().withProperty("spring.application.name", "admin"), mock(DataPermissionCache.class));

        TenantContextHolder.setTenantId("tenant");
        try {
            catalog.synchronize(SecurityOperationDeclarations.discover(beans()));
        } finally {
            TenantContextHolder.clear();
        }
        assertThat(existing.getPermissionId()).isEqualTo(7L);
        assertThat(existing.getName()).isEqualTo("编辑文档");
        assertThat(existing.getRequiresPolicy()).isTrue();
        assertThat(retired.getEnabled()).isFalse();
        verify(permissions).save(org.mockito.ArgumentMatchers.argThat(permission ->
                permission instanceof DataPermissionResource
                        && permission.getCode().equals("document")
                        && permission.getMethodSignatures().contains("#list()")
                        && permission.getMethodSignatures().contains("#detail()")
                        && permission.getResourceCode().equals("document")
                        && permission.getTenantBy().equals("tenant")));
    }

    private DefaultListableBeanFactory beans() {
        final var beans = new DefaultListableBeanFactory();
        beans.registerBeanDefinition("documents", new RootBeanDefinition(Documents.class));
        return beans;
    }

    @DataResource(value = "document", name = "文档")
    static class Document {
    }

    static class UnmappedDocument {
    }

    static class UnmappedQueries {
        @DataPermission(resource = UnmappedDocument.class)
        public void list() {
        }
    }

    static class Documents {
        @DataPermission(resource = Document.class)
        public void list() {
        }

        @DataPermission(resource = Document.class)
        public void detail() {
        }

        @AbacAuthorize(permission = "document:edit", name = "编辑文档", requirePolicy = true)
        public void edit() {
        }

        public void unprotected() {
        }
    }
}
