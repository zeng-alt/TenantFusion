package com.github.zeng.alt.event.jdbc;

import java.time.Instant;

/**
 * 不加载事件正文的处理记录摘要。
 *
 * @param kind 记录来源
 * @param id 框架记录编号
 * @param status 框架原始状态
 * @param eventType 事件类型
 * @param handlerId 监听器或处理器
 * @param eventKey 业务分组键，Modulith 为空字符串
 * @param createdAt 创建时间
 * @param completedAt 完成时间，尚未完成时为空
 * @param attempts Modulith 完成尝试次数或 Outbox 失败次数
 * @param nextRetryAt Outbox 下次尝试时间
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record EventRecordVO(
    EventKind kind,
    String id,
    String status,
    String eventType,
    String handlerId,
    String eventKey,
    Instant createdAt,
    Instant completedAt,
    int attempts,
    Instant nextRetryAt
) {
}
