package com.github.zeng.alt.event.jdbc;

/**
 * 服务实际使用的固定事件存储，不暴露数据库连接凭据。
 *
 * @param serviceId 服务标识
 * @param schema 固定 schema
 * @param publicationTable Modulith 表名
 * @param outboxTable Outbox 表名
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record EventSourceVO(
    String serviceId,
    String schema,
    String publicationTable,
    String outboxTable
) {
}
