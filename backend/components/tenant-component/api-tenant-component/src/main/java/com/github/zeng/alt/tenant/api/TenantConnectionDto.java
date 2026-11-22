package com.github.zeng.alt.tenant.api;

/**
 * 仅供服务端连接池装配的连接配置，不作为管理页面的响应。
 *
 * @param url JDBC 地址
 * @param username 数据库账号
 * @param password 数据库密码
 * @param driverClassName JDBC 驱动类
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record TenantConnectionDto(
    String url,
    String username,
    String password,
    String driverClassName
) {
    @Override
    public String toString() {
        return "TenantConnectionDto[credentials=masked]";
    }
}
