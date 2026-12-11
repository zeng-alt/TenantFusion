package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.domain.base.BasePage;
import com.github.zeng.alt.admin.domain.model.AbacPermissionCatalogVO;
import com.github.zeng.alt.admin.domain.model.SecurityOperationVO;
import com.github.zeng.alt.admin.infrastructure.entity.AbacPermissionResource;
import com.github.zeng.alt.admin.infrastructure.entity.BusinessPermission;
import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionResource;
import com.github.zeng.alt.admin.infrastructure.repository.BusinessPermissionRepository;
import com.github.zeng.alt.admin.domain.model.DataPermissionCatalogQuery;
import com.github.zeng.alt.admin.domain.model.DataPermissionCatalogVO;
import com.github.zeng.alt.security.data.core.DataPermissionProperties;
import com.github.zeng.alt.security.data.cache.DataPermissionCache;
import com.github.zeng.alt.security.data.remote.dto.DataPermissionDefinitionDto;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Option;
import org.springframework.core.env.Environment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.modulith.NamedInterface;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Admin 在各租户的权限主表登记和读取当前服务的业务权限。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@NamedInterface("security")
public class SecurityOperationCatalog {
    private final BusinessPermissionRepository permissions;
    private final DataPermissionCache dataCache;
    private final String service;
    private final String defaultTenant;

    public SecurityOperationCatalog(BusinessPermissionRepository permissions, Environment environment, DataPermissionCache dataCache) {
        this.permissions = permissions;
        this.dataCache = dataCache;
        this.service = environment.getRequiredProperty("spring.application.name");
        this.defaultTenant = environment.getProperty("alt.tenant.default-tenant-id", "master");
    }

    public String serviceId() {
        return service;
    }

    String defaultTenantId() {
        return defaultTenant;
    }

    List<SecurityOperationVO> list(String tenant, SecurityOperationKind kind) {
        return permissions.findByTenantByAndServiceIdAndResourceTypeAndEnabledTrueOrderByCode(
                tenant, service, kind.name()).stream().map(this::toVO).toList();
    }

    public List<SecurityOperationVO> listDataOperations() {
        return permissions.findByTenantByAndResourceTypeAndEnabledTrueOrderByServiceIdAscCodeAsc(
                TenantContextHolder.getTenantId(), SecurityOperationKind.DATA.name())
                .stream().map(this::toVO).toList();
    }

    public Page<DataPermissionCatalogVO> pageDataOperations(DataPermissionCatalogQuery query) {
        final String keyword = Option.of(query.keyword()).map(String::strip)
                .map(value -> value.toLowerCase(Locale.ROOT)).getOrElse("");
        return permissions.pageDataOperations(TenantContextHolder.getTenantId(),
                Option.of(query.serviceId()).getOrElse(""), keyword, BasePage.toPage(query.pageNo(), query.pageSize()));
    }

    public List<String> listDataOperationServices() {
        return permissions.listDataOperationServices(TenantContextHolder.getTenantId());
    }

    Page<AbacPermissionCatalogVO> pageAbacOperations(String tenant, String serviceId, String keyword, Pageable pageable) {
        return permissions.pageAbacOperations(tenant, serviceId, keyword, pageable)
                .map(permission -> new AbacPermissionCatalogVO(permission.getCode(), permission.getName(),
                        permission.getServiceId(), service.equals(permission.getServiceId())));
    }

    List<String> listAbacOperationServices(String tenant) {
        return permissions.listAbacOperationServices(tenant);
    }

    public Option<SecurityOperationVO> find(SecurityOperationKind kind, String operation) {
        return findPermission(kind, operation).map(this::toVO);
    }

    public Option<BusinessPermission> findPermission(SecurityOperationKind kind, String operation) {
        return findPermission(kind, service, operation);
    }

    public Option<BusinessPermission> findPermission(SecurityOperationKind kind, String serviceId, String operation) {
        return permissions.findByTenantByAndServiceIdAndResourceTypeAndCodeAndEnabledTrue(
                TenantContextHolder.getTenantId(), serviceId, kind.name(), operation);
    }

    /** 判断当前服务的指定 ABAC 定义是否启用。 */
    boolean isAbacEnabled(String tenant, String operation) {
        return permissions.findEnabledAbacPermissionId(tenant, service, operation).isDefined();
    }

    /** 在规则维护事务中读取并锁定启用的数据权限定义。 */
    public Option<DataPermissionResource> findDataPermissionForUpdate(String serviceId, String operation) {
        return permissions.findDataPermissionForUpdate(TenantContextHolder.getTenantId(), serviceId, operation);
    }

    /** 规则变更提交后清理对应权限和角色的运行时缓存。 */
    public void invalidateDataRule(String tenant, DataPermissionResource permission, String roleCode) {
        dataCache.invalidateRule(tenant, permission.getServiceId(), permission.getCode(), roleCode);
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW,
            rollbackFor = Exception.class)
    public void synchronizeData(String serviceId, List<DataPermissionDefinitionDto> definitions) {
        final String tenant = TenantContextHolder.getTenantId();
        final var registered = permissions.findByTenantByAndServiceId(tenant, serviceId).stream()
                .filter(permission -> SecurityOperationKind.DATA.name().equals(permission.getResourceType()))
                .collect(Collectors.toMap(BusinessPermission::getCode, permission -> permission));
        definitions.forEach(definition -> {
            final var operation = new SecurityOperationVO(definition.code(), definition.name(), definition.resource(),
                    List.of(), false, serviceId);
            save(tenant, SecurityOperationKind.DATA, operation, registered.remove(definition.code()));
        });
        registered.values().forEach(permission -> permission.setEnabled(false));
        dataCache.invalidateService(tenant, serviceId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void synchronize(List<SecurityOperationDeclarations.Definition> definitions, DataPermissionProperties properties) {
        final String tenant = TenantContextHolder.getTenantId();
        final var registered = permissions.findByTenantByAndServiceId(tenant, service).stream().collect(
                Collectors.toMap(permission -> permission.getResourceType() + ":" + permission.getCode(), permission -> permission));
        final var byKind = definitions.stream().collect(Collectors.groupingBy(
                SecurityOperationDeclarations.Definition::kind,
                Collectors.groupingBy(SecurityOperationDeclarations.Definition::code, TreeMap::new, Collectors.toList())));
        byKind.forEach((kind, group) -> group.forEach((code, methods) -> {
            final var operation = operation(methods, properties);
            save(tenant, kind, operation, registered.remove(kind.name() + ":" + code));
        }));
        registered.values().forEach(permission -> permission.setEnabled(false));
        dataCache.invalidateService(tenant, service);
    }

    private void save(String tenant, SecurityOperationKind kind, SecurityOperationVO operation, BusinessPermission existing) {
        final var permission = existing == null ? createPermission(tenant, kind, operation) : existing;
        permission.setName(operation.name());
        permission.setResourceCode(operation.resource());
        permission.setMethodSignatures(String.join("\n", operation.methods()));
        permission.setRequiresPolicy(operation.requiresPolicy());
        permission.setEnabled(true);
        if (existing == null) {
            permissions.save(permission);
        }
    }

    private BusinessPermission createPermission(String tenant, SecurityOperationKind kind, SecurityOperationVO operation) {
        final BusinessPermission permission = kind == SecurityOperationKind.DATA
                ? new DataPermissionResource() : new AbacPermissionResource();
        permission.setTenantBy(tenant);
        permission.setServiceId(operation.serviceId());
        permission.setCode(operation.code());
        return permission;
    }

    private SecurityOperationVO toVO(BusinessPermission permission) {
        return new SecurityOperationVO(permission.getCode(), permission.getName(), permission.getResourceCode(),
                permission.getMethodSignatures().lines().toList(), permission.isRequiresPolicy(), permission.getServiceId());
    }

    private SecurityOperationVO operation(
            List<SecurityOperationDeclarations.Definition> methods, DataPermissionProperties properties
    ) {
        final var first = methods.getFirst();
        if (methods.stream().anyMatch(method -> !method.name().equals(first.name())
                || !method.resourceType().equals(first.resourceType())
                || !method.resource().equals(first.resource()) || method.requiresPolicy() != first.requiresPolicy())) {
            throw new IllegalArgumentException("Conflicting declarations for security operation " + first.code());
        }
        return new SecurityOperationVO(first.code(), first.name(), resource(first, properties),
                methods.stream().map(SecurityOperationDeclarations.Definition::method).distinct().toList(),
                first.requiresPolicy(), service);
    }

    private String resource(SecurityOperationDeclarations.Definition definition, DataPermissionProperties properties) {
        if (definition.kind() == SecurityOperationKind.ABAC || StringUtils.hasText(definition.resource())) {
            return definition.resource();
        }
        return properties.getResources().entrySet().stream()
                .filter(entry -> entry.getValue().getEntity().getName().equals(definition.resourceType()))
                .map(Map.Entry::getKey).findFirst().orElseThrow(() ->
                        new IllegalArgumentException("Unregistered data resource for " + definition.method()));
    }
}
