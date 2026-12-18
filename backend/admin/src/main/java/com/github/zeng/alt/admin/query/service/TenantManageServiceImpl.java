package com.github.zeng.alt.admin.query.service;

import com.github.zeng.alt.admin.domain.command.TenantCreateCmd;
import com.github.zeng.alt.admin.domain.command.TenantUpdateCmd;
import com.github.zeng.alt.admin.domain.event.TenantActivatedEvent;
import com.github.zeng.alt.admin.domain.port.query.TenantPageQuery;
import com.github.zeng.alt.admin.domain.port.query.TenantVO;
import com.github.zeng.alt.admin.infrastructure.repository.TenantManageRepository;
import com.github.zeng.alt.admin.infrastructure.tenantstore.PlatformTenantHelper;
import com.github.zeng.alt.admin.infrastructure.tenantstore.TenantConnectionTemplate;
import com.github.zeng.alt.admin.infrastructure.tenantstore.TenantDatabaseTemplate;
import com.github.zeng.alt.admin.query.api.TenantManageService;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.tenant.api.TenantRoutingRegistry;
import io.vavr.control.Either;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 租户基础资料和生命周期管理，仅接受 master 的 1 号登录身份。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class TenantManageServiceImpl implements TenantManageService {
    private final TenantManageRepository repository;
    private final TenantRoutingRegistry routing;
    private final TenantConnectionTemplate connections;
    private final TenantDatabaseTemplate databases;
    private final PlatformTenantHelper authorization;
    private final ApplicationEventPublisher events;

    @Override
    public Page<TenantVO> page(TenantPageQuery query) {
        authorization.requireAdmin();
        return repository.page(query);
    }

    @Override
    @Transactional(transactionManager = "tenantManageTransactionManager", rollbackFor = Exception.class)
    public Either<String, TenantVO> create(TenantCreateCmd command) {
        authorization.requireAdmin();
        if (repository.exists(command.tenantId())) {
            return Either.left("租户标识已存在或已删除，不能重复使用");
        }
        if ("SCHEMA".equals(command.isolationMode()) && (!org.springframework.util.StringUtils.hasText(command.schemaName())
                || "public".equalsIgnoreCase(command.schemaName()))) {
            return Either.left("Schema 隔离需要填写独立的模式名，不能使用共享 public 模式");
        }
        if (repository.existsLocation(command)) {
            return Either.left("目标数据库或 Schema 已分配给其他独立租户，请选择其他位置");
        }
        return connections.getSelection(command.sourceId(), command.databaseName())
                .flatMap(selection -> databases.create(command, selection))
                .map(selection -> repository.create(command, selection, UserContextHolder.getUsername()))
                .peek(tenant -> refreshTenant(tenant, false));
    }

    @Override
    @Transactional(transactionManager = "tenantManageTransactionManager", rollbackFor = Exception.class)
    public Either<String, TenantVO> update(String tenantId, TenantUpdateCmd command) {
        authorization.requireAdmin();
        if ("master".equals(tenantId) && !command.enabled()) {
            return Either.left("内置 master 租户不能停用");
        }
        return repository.findById(tenantId).toEither("租户不存在")
                .map(previous -> {
                    final var updated = repository.update(tenantId, command, UserContextHolder.getUsername());
                    refreshTenant(updated, previous.enabled());
                    return updated;
                });
    }

    private void refreshTenant(TenantVO tenant, boolean previouslyEnabled) {
        routing.evict(tenant.tenantId());
        if (tenant.enabled() && !previouslyEnabled) {
            events.publishEvent(new TenantActivatedEvent(tenant.tenantId()));
        }
    }

    @Override
    @Transactional(transactionManager = "tenantManageTransactionManager", rollbackFor = Exception.class)
    public Either<String, String> delete(String tenantId) {
        authorization.requireAdmin();
        if ("master".equals(tenantId)) {
            return Either.left("内置 master 租户不能删除");
        }
        return repository.findById(tenantId).toEither("租户不存在")
                .filterOrElse(tenant -> !tenant.enabled(), tenant -> "请先停用租户，再删除")
                .peek(tenant -> repository.delete(tenantId, UserContextHolder.getUsername()))
                .peek(tenant -> routing.evict(tenantId)).map(TenantVO::tenantId);
    }

}
