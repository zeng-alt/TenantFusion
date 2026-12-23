package com.github.zeng.alt.workflow.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * 设置审批人关系。
 *
 * @param kind manager、department 或 proxy
 * @param principal 员工账号或部门编码，代理时由服务端确定
 * @param substitute 目标账号，留空删除
 * @param startsAt 代理开始时间
 * @param endsAt 代理结束时间
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record AssignmentCmd(
    @NotBlank String kind,
    @Size(max = 128) String principal,
    @Size(max = 128) String substitute,
    LocalDateTime startsAt,
    LocalDateTime endsAt
) {
}
