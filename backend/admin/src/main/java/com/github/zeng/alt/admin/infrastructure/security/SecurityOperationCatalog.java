package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.domain.port.query.AbacPermissionCatalogVO;
import com.github.zeng.alt.admin.domain.port.query.DataPermissionCatalogQuery;
import com.github.zeng.alt.admin.domain.port.query.DataPermissionCatalogVO;
import com.github.zeng.alt.admin.domain.port.query.SecurityOperationVO;
import com.github.zeng.alt.admin.infrastructure.entity.AbacPermissionResource;
import com.github.zeng.alt.admin.infrastructure.entity.BusinessPermission;
import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionResource;
import com.github.zeng.alt.admin.infrastructure.repository.BusinessPermissionRepository;
import com.github.zeng.alt.security.data.cache.DataPermissionCache;
import com.github.zeng.alt.security.data.remote.dto.DataPermissionDefinitionDto;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Option;
import org.jspecify.annotations.Nullable;
import org.springframework.core.env.Environment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.modulith.NamedInterface;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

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
        final String keyword = Option.of(query.getKeyword()).map(String::strip)
                .map(value -> value.toLowerCase(Locale.ROOT)).getOrElse("");
        return permissions.pageDataOperations(TenantContextHolder.getTenantId(),
                Option.of(query.getServiceId()).getOrElse(""), keyword, query.toPage(Sort.unsorted()));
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
    public Option<DataPermissionResource> lockDataPermission(String tenant, @Nullable String serviceId, String operation) {
        final String selectedService = StringUtils.hasText(serviceId) ? serviceId : service;
        return permissions.findDataPermissionForUpdate(tenant, selectedService, operation);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void synchronizeData(String serviceId, List<DataPermissionDefinitionDto> definitions) {
        final String tenant = TenantContextHolder.getTenantId();
        final var registered = permissions.findByTenantByAndServiceId(tenant, serviceId).stream()
                .filter(permission -> SecurityOperationKind.DATA.name().equals(permission.getResourceType())).toList();
        final var operations = definitions.stream().map(definition -> new SecurityOperationVO(
                definition.code(), definition.name(), definition.resource(), List.of(), false, serviceId)).toList();
        replace(tenant, registered, Map.of(SecurityOperationKind.DATA, operations));
        dataCache.invalidateService(tenant, serviceId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void synchronize(List<SecurityOperationDeclarations.Definition> definitions) {
        final String tenant = TenantContextHolder.getTenantId();
        final var byKind = definitions.stream().collect(Collectors.groupingBy(
                SecurityOperationDeclarations.Definition::kind,
                Collectors.groupingBy(SecurityOperationDeclarations.Definition::code, TreeMap::new, Collectors.toList())));
        final var operations = new EnumMap<SecurityOperationKind, List<SecurityOperationVO>>(SecurityOperationKind.class);
        byKind.forEach((kind, group) -> operations.put(kind, group.values().stream().map(this::operation).toList()));
        replace(tenant, permissions.findByTenantByAndServiceId(tenant, service), operations);
        dataCache.invalidateService(tenant, service);
    }

    /** 只读取启用的定义。角色、授权关系和策略均留在原租户。 */
    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    public Map<SecurityOperationKind, List<SecurityOperationVO>> definitions() {
        return Map.of(SecurityOperationKind.ABAC, list(TenantContextHolder.getTenantId(), SecurityOperationKind.ABAC),
                SecurityOperationKind.DATA, listDataOperations());
    }

    /** 在新租户的业务事务中按服务和权限编码登记定义。 */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void synchronizeTenant(Map<SecurityOperationKind, List<SecurityOperationVO>> definitions) {
        final String tenant = TenantContextHolder.getTenantId();
        final var registered = permissions.findByTenantBy(tenant).stream()
                .filter(item -> service.equals(item.getServiceId()) || item instanceof DataPermissionResource).toList();
        replace(tenant, registered, definitions);
        Stream.concat(registered.stream().map(BusinessPermission::getServiceId),
                        definitions.values().stream().flatMap(List::stream).map(SecurityOperationVO::serviceId))
                .distinct().forEach(serviceId -> dataCache.invalidateService(tenant, serviceId));
    }

    private void replace(
            String tenant,
            List<BusinessPermission> registered,
            Map<SecurityOperationKind, List<SecurityOperationVO>> definitions
    ) {
        final var previous = registered.stream().collect(Collectors.toMap(
                item -> new OperationKey(item.getServiceId(), item.getResourceType(), item.getCode()), item -> item));
        definitions.forEach((kind, operations) -> operations.forEach(operation -> {
            final var key = new OperationKey(operation.serviceId(), kind.name(), operation.code());
            save(tenant, kind, operation, previous.remove(key));
        }));
        previous.values().forEach(permission -> permission.setEnabled(false));
    }

    private record OperationKey(String service, String kind, String code) {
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
        return new SecurityOperationVO(
                permission.getCode(),
                permission.getName(),
                permission.getResourceCode(),
                permission.getMethodSignatures().lines().toList(),
                Boolean.TRUE.equals(permission.getRequiresPolicy()),
                permission.getServiceId()
        );
    }

    private SecurityOperationVO operation(List<SecurityOperationDeclarations.Definition> methods) {
        final var first = methods.getFirst();
        if (methods.stream().anyMatch(method -> !method.name().equals(first.name())
                || !method.resourceType().equals(first.resourceType())
                || !method.resource().equals(first.resource()) || method.requiresPolicy() != first.requiresPolicy())) {
            throw new IllegalArgumentException("Conflicting declarations for security operation " + first.code());
        }
        return new SecurityOperationVO(first.code(), first.name(), first.resource(),
                methods.stream().map(SecurityOperationDeclarations.Definition::method).distinct().toList(),
                first.requiresPolicy(), service);
    }
}
