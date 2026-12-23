package com.github.zeng.alt.notification.server;

/**
 * 当前用户在线收到的消息，不下发内部路由和去重信息。
 *
 * @param id 收件箱消息编号，临时消息为空
 * @param subject 标题
 * @param content 正文
 * @param category 消息类别
 * @param referenceId 来源业务标识
 * @param targetPath 站内跳转路径
 * @param persistent 是否已存入收件箱
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record NotificationPushVO(
    String id,
    String subject,
    String content,
    String category,
    String referenceId,
    String targetPath,
    boolean persistent
) {
}
