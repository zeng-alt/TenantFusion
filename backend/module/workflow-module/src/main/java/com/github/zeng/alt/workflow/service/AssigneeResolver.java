package com.github.zeng.alt.workflow.service;

import java.util.Map;

/**
 * 通过有序 Bean 为发起时的审批人变量提供自定义解析。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@FunctionalInterface
public interface AssigneeResolver {
    Map<String, String> resolve(String initiator, Map<String, Object> variables);
}
