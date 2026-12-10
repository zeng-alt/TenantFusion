package com.github.zeng.alt.event.jdbc;

/**
 * 原始持久化事件详情，不反序列化业务事件类型。
 *
 * @param record 记录摘要
 * @param payload 原始事件正文
 * @param context 原始上下文，Modulith 上下文包含在正文包装中
 * @param failureReason 最后一次失败原因，Modulith 未持久化异常详情
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record EventDetailVO(
    EventRecordVO record,
    String payload,
    String context,
    String failureReason
) {
}
