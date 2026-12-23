package com.github.zeng.alt.notification.server;

import java.time.LocalDateTime;

/**
 * 当前用户的收件箱条目。
 *
 * @param id 消息标识
 * @param subject 标题
 * @param content 正文
 * @param category 消息类别
 * @param referenceId 来源业务标识
 * @param targetPath 站内跳转路径
 * @param sentAt 发送时间
 * @param readAt 阅读时间
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record InboxVO(
    String id,
    String subject,
    String content,
    String category,
    String referenceId,
    String targetPath,
    LocalDateTime sentAt,
    LocalDateTime readAt
) {
}
