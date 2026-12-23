package com.github.zeng.alt.notification;

/**
 * 通知发送与事件发布入口。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@FunctionalInterface
public interface NotificationTemplate {
    void send(Notification notice);
}
