package com.github.zeng.alt.admin.infrastructure.entity;

import org.hibernate.boot.model.naming.PhysicalNamingStrategySnakeCaseImpl;
import org.hibernate.cfg.Configuration;
import org.hibernate.resource.beans.spi.ManagedBeanRegistry;
import org.hibernate.resource.beans.spi.ProvidedInstanceManagedBeanImpl;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 保留实体生命周期回调，在独立 H2 测试中替换依赖 Spring 的外部监听器。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class AdminJpaTestHelper {
    private AdminJpaTestHelper() {
    }

    public static Configuration h2(String database) {
        final var beans = mock(ManagedBeanRegistry.class);
        when(beans.getBean(any())).thenAnswer(call ->
                new ProvidedInstanceManagedBeanImpl<>(mock(call.<Class<?>>getArgument(0))));
        final var configuration = new Configuration()
                .setProperty("hibernate.connection.url", "jdbc:h2:mem:" + database)
                .setProperty("hibernate.hbm2ddl.auto", "create-drop")
                .setPhysicalNamingStrategy(new PhysicalNamingStrategySnakeCaseImpl());
        configuration.getStandardServiceRegistryBuilder().addService(ManagedBeanRegistry.class, beans);
        List.of(Department.class, User.class, UserRole.class, Role.class, UserResource.class, RolePermission.class,
                DictType.class, DictData.class, MenuResource.class, HttpResource.class, Permission.class,
                DataPermissionResource.class, DataPermissionEntity.class, PolicyRule.class, AbacPermissionResource.class)
                .forEach(configuration::addAnnotatedClass);
        return configuration;
    }
}
