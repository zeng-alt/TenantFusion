package com.github.zeng.alt.security.data.jpa.fill;

import com.github.zeng.alt.api.tenant.TenantAuditable;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.security.data.column.DataColumnFillContext;
import com.github.zeng.alt.security.data.spi.DataColumnValueResolver;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Option;
import jakarta.persistence.PrePersist;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.util.ClassUtils;
import org.springframework.util.StringUtils;
import org.springframework.util.function.SingletonSupplier;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 在 JPA 新增回调中为已启用填充的空属性提供默认值。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class DataColumnInsertListener implements SmartInitializingSingleton {
    private final DataColumnInsertBindings bindings;
    private final SingletonSupplier<Map<String, DataColumnValueResolver<?>>> resolvers;

    DataColumnInsertListener(DataColumnInsertBindings bindings, ObjectProvider<DataColumnValueResolver<?>> providers) {
        this.bindings = bindings;
        this.resolvers = SingletonSupplier.of(() -> providers.orderedStream().collect(Collectors.toUnmodifiableMap(
                DataColumnValueResolver::columnType, Function.identity(), (first, second) -> {
                    throw new IllegalStateException("数据权限列默认值解析器重复注册: " + first.columnType());
                })));
    }

    @Override
    public void afterSingletonsInstantiated() {
        resolvers.obtain();
    }

    /** 仅为当前实体的空字段解析并写入新增默认值。 */
    @PrePersist
    public void prePersist(Object entity) {
        final var properties = bindings.forEntity(ClassUtils.getUserClass(entity));
        if (properties.isEmpty()) {
            return;
        }
        final var context = context(entity);
        final var resolverByCode = resolvers.obtain();
        for (var property : properties) {
            if (property.read(entity) != null) {
                continue;
            }
            Option.of(resolverByCode.get(property.code()))
                    .getOrElseThrow(() -> new IllegalStateException("未注册数据权限列默认值解析器: " + property.code()))
                    .resolve(context).forEach(value -> property.write(entity, value));
        }
    }

    private DataColumnFillContext context(Object entity) {
        final Option<String> tenant = Option.of(entity).filter(TenantAuditable.class::isInstance)
                .map(TenantAuditable.class::cast).flatMap(value -> Option.of(value.getTenantBy()))
                .filter(StringUtils::hasText)
                .orElse(() -> Option.of(TenantContextHolder.getTenantId()).filter(StringUtils::hasText));
        final var user = Option.of(UserContextHolder.getSecurityUser());
        final var department = user.filter(identity -> tenant.exists(target -> target.equals(identity.getTenant())))
                .flatMap(identity -> Option.of(identity.getIdentityDepartmentId()));
        return new DataColumnFillContext(tenant, user.flatMap(identity -> Option.of(identity.getId())), department);
    }
}
