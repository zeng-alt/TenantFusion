package com.github.zeng.alt.workflow.model;

import com.github.zeng.alt.security.xss.XssMode;
import com.github.zeng.alt.security.xss.XssPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Map;

/**
 * 当前登录用户发起的任务操作。
 *
 * @param action 操作类型
 * @param comment 审批意见
 * @param target 目标账号
 * @param node 退回目标节点
 * @param variables 表单变量
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record ApprovalCmd(
    @NotBlank String action,
    @Size(max = 2000) String comment,
    @Size(max = 128) String target,
    @Size(max = 255) String node,
    @XssPolicy(XssMode.STRUCTURED) Map<String, Object> variables
) {
}
