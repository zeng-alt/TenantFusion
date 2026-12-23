package com.github.zeng.alt.notification;

/**
 * 宿主可贡献邮件、短信或 Webhook 等通知渠道。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@FunctionalInterface
public interface NotificationChannel {
    void deliver(Notification notice);
}
