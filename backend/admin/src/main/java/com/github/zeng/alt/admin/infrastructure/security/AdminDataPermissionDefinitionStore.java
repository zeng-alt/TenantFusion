package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.domain.event.TenantActivatedEvent;
import com.github.zeng.alt.security.data.remote.dto.DataPermissionDefinitionDto;
import com.github.zeng.alt.security.data.server.DataPermissionDefinitionStore;
import com.github.zeng.alt.tenant.api.TenantMetadataProvider;
import io.vavr.control.Either;
import jakarta.persistence.EntityManagerFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Admin 在各租户的统一权限表登记调用方自己的 DATA 定义。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class AdminDataPermissionDefinitionStore implements DataPermissionDefinitionStore {
    private static final Pattern SERVICE_ID = Pattern.compile("[a-zA-Z0-9_][a-zA-Z0-9_.-]{0,99}");
    private final SecurityOperationCatalog catalog;
    private final ObjectProvider<TenantMetadataProvider> tenants;
    private final EntityManagerFactory entityManagerFactory;

    @Override
    public Either<String, Boolean> replace(String service, List<DataPermissionDefinitionDto> definitions) {
        if (!SERVICE_ID.matcher(service).matches() || catalog.serviceId().equals(service)) {
            return Either.left("无效的数据权限发布服务");
        }
        if (definitions.stream().anyMatch(definition -> !definition.resource().equals(definition.code()))) {
            return Either.left("数据权限编码必须与资源编码一致");
        }
        if (definitions.stream().map(DataPermissionDefinitionDto::resource).distinct().count() != definitions.size()) {
            return Either.left("同一服务的数据资源不能重复");
        }
        withoutRequestSession(() -> SecurityOperationCatalogConfiguration.forEachTenant(catalog.defaultTenantId(),
                tenants, ignored -> catalog.synchronizeData(service, definitions)));
        return Either.right(true);
    }

    /** 租户元数据提交后，业务数据源才能按新租户路由。 */
    @TransactionalEventListener
    public void registerTenant(TenantActivatedEvent event) {
        withoutRequestSession(() -> {
            final var definitions = SecurityOperationCatalogConfiguration.withTenant(
                    catalog.defaultTenantId(), catalog::definitions);
            SecurityOperationCatalogConfiguration.withTenant(event.tenantId(),
                    () -> catalog.synchronizeTenant(definitions));
        });
    }

    private void withoutRequestSession(Runnable action) {
        // MVC 请求的 EntityManager 已绑定原租户，不能用于其他租户的目录事务。
        final Object requestPersistence = TransactionSynchronizationManager.unbindResourceIfPossible(entityManagerFactory);
        try {
            action.run();
        } finally {
            if (requestPersistence != null) {
                TransactionSynchronizationManager.bindResource(entityManagerFactory, requestPersistence);
            }
        }
    }
}
