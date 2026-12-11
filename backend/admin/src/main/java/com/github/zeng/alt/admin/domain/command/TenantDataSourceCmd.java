package com.github.zeng.alt.admin.domain.command;

import com.github.zeng.alt.security.xss.XssMode;
import com.github.zeng.alt.security.xss.XssPolicy;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 数据源连接维护请求。
 *
 * @param sourceName 数据源名称
 * @param dbType PG 或 H2
 * @param jdbcUrl 默认数据库的 JDBC 地址
 * @param username 数据库账号
 * @param password 密码，编辑时留空沿用已保存密码
 * @param enabled 是否可供新租户选择
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record TenantDataSourceCmd(
    @NotBlank @Size(max = 128) String sourceName,
    @NotBlank @Pattern(regexp = "PG|H2") String dbType,
    @NotBlank @Size(max = 2048) String jdbcUrl,
    @NotNull @Size(max = 255) String username,
    @XssPolicy(XssMode.STRUCTURED)
    @Size(max = 512) String password,
    @NotNull Boolean enabled
) {
    @Override
    public String toString() {
        return "TenantDataSourceCmd[credentials=masked]";
    }
}
