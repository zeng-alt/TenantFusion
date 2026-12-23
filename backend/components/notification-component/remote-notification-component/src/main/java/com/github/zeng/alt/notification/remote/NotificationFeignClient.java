package com.github.zeng.alt.notification.remote;

import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.feign.api.ServiceCall;
import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.notification.Notification;
import com.github.zeng.alt.notification.NotificationApi;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 内部服务调用，无需登录用户，支持定时任务投递。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@ServiceCall(mode = ServiceCallMode.SERVICE)
@FeignClient(name = "${alt.notification.remote.service-id:admin-application}", contextId = "notificationAdmin",
        url = "${alt.notification.remote.base-url:http://127.0.0.1:8080}",
        configuration = NotificationFeignConfiguration.class)
public interface NotificationFeignClient {
    @PostMapping(NotificationApi.SEND_PATH)
    RestResponse<Void> send(@RequestParam(NotificationApi.TENANT) String tenant, @RequestBody Notification notice);
}
