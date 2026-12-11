package com.github.zeng.alt.admin.infrastructure.tenantstore;

import org.springframework.modulith.NamedInterface;
/**
 * 独立租户库中的连接配置，只在服务端使用。
 *
 * @param sourceId 数据源标识
 * @param sourceName 名称
 * @param dbType 数据库类型
 * @param jdbcUrl 连接地址
 * @param username 数据库账号
 * @param passwordCipher 密码密文
 * @param passwordSet 是否配置密码
 * @param origin 配置来源
 * @param configKey 配置文件中的键
 * @param defaultDatabase 默认数据库
 * @param revision 连接版本
 * @param enabled 是否启用
 * @param tenantCount 关联租户数量
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@NamedInterface("tenantstore")
public record TenantDataSourceDto(
    String sourceId,
    String sourceName,
    String dbType,
    String jdbcUrl,
    String username,
    String passwordCipher,
    boolean passwordSet,
    String origin,
    String configKey,
    String defaultDatabase,
    String revision,
    boolean enabled,
    long tenantCount
) {
}
