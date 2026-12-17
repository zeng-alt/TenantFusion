package com.github.zeng.alt.admin.query.api.dto;

import java.util.Map;
import java.util.Set;

/**
 * 权限矩阵中的一行，未配置规则的资源也参与分页。
 *
 * @param id 资源主键，用于区分不同服务中的同名资源
 * @param serviceId 所属服务
 * @param resource 数据资源编码
 * @param resourceName 数据资源名称
 * @param enabled 资源是否仍在服务中启用
 * @param rules 按角色编码索引的已有规则，缺失表示该角色未配置规则
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record DataPermissionMatrixVO(
    Long id,
    String serviceId,
    String resource,
    String resourceName,
    boolean enabled,
    Map<String, RuleVO> rules
) {
    /**
     * 单个角色对当前资源的授权。
     *
     * @param id 规则主键，用于修改和取消授权
     * @param scope 数据范围编码
     * @param departmentIds 指定部门集合
     * @param enabled 规则是否启用
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    public record RuleVO(
        Long id,
        String scope,
        Set<Long> departmentIds,
        boolean enabled
    ) {
    }
}
