package com.github.zeng.alt.notification;

/**
 * 服务间投递端点，租户参数用于在开启事务前确定数据源。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface NotificationApi {
    String SEND_PATH = "/v1/internal/notifications";
    String TENANT = "tenant";
}
