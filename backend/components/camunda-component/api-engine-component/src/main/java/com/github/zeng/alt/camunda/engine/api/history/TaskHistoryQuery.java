package com.github.zeng.alt.camunda.engine.api.history;

/**
 * 历史任务查询条件。
 *
 * @param tenant 可访问的租户
 * @param assignee 办理人
 * @param instance 实例编号
 * @param finished 是否办结
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record TaskHistoryQuery(
    String tenant,
    String assignee,
    String instance,
    Boolean finished
) {
}
