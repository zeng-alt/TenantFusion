package com.github.zeng.alt.workflow.model;

import java.time.LocalDateTime;

/**
 * 组织或代理关系。
 *
 * @param id 关系标识
 * @param kind 关系类型
 * @param principal 本人或部门
 * @param substitute 负责人或代理人
 * @param startsAt 生效时间
 * @param endsAt 到期时间
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record AssignmentVO(
    String id,
    String kind,
    String principal,
    String substitute,
    LocalDateTime startsAt,
    LocalDateTime endsAt
) {
}
