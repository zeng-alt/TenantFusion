package com.github.zeng.alt.notification.server;

import com.github.zeng.alt.notification.Notification;

/**
 * 服务端投递时关联存储生成的编号，发送方无需提供收件箱 ID。
 *
 * @param id 收件箱消息编号，临时消息为空
 * @param notice 带租户及收件账号的通知
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record InboxDeliveryDto(
    String id,
    Notification notice
) {
}
