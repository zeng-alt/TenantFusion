package com.github.zeng.alt.admin.domain.port.query;

/**
 * 管理页面的数据源视图，不返回密码或密文。
 *
 * @param sourceId 数据源标识
 * @param sourceName 数据源名称
 * @param dbType 数据库类型
 * @param jdbcUrl 默认数据库连接地址
 * @param username 数据库账号
 * @param passwordSet 是否已设置密码
 * @param origin MANAGED、PRIMARY 或 CONFIG
 * @param defaultDatabase 默认数据库
 * @param enabled 是否启用
 * @param tenantCount 关联的未删除租户数量
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record TenantDataSourceVO(
    String sourceId,
    String sourceName,
    String dbType,
    String jdbcUrl,
    String username,
    boolean passwordSet,
    String origin,
    String defaultDatabase,
    boolean enabled,
    long tenantCount
) {
}
