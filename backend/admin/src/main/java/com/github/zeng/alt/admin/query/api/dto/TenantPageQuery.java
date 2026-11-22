package com.github.zeng.alt.admin.query.api.dto;

/**
 * 数据源下的租户分页条件，由 HTTP 入口完成校验。
 *
 * @param keyword 标识或名称关键字
 * @param enabled 访问状态
 * @param sourceId 数据源过滤，可空
 * @param pageNo 页码
 * @param pageSize 每页数量
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record TenantPageQuery(
    String keyword,
    Boolean enabled,
    String sourceId,
    int pageNo,
    int pageSize
) {
}
