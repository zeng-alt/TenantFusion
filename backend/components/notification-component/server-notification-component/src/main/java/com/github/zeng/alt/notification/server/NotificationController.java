package com.github.zeng.alt.notification.server;

import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.security.ServiceCallAuthentication;
import com.github.zeng.alt.notification.Notification;
import com.github.zeng.alt.notification.NotificationApi;
import com.github.zeng.alt.notification.NotificationTemplate;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户只可读取自己的消息，投递入口仅供已认证的内部服务调用。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RestController
@RequiredArgsConstructor
public class NotificationController {
    public static final String INBOX = "/v1/notifications/inbox";
    private final NotificationTemplate notifications;
    private final InboxService inbox;

    @PostMapping(NotificationApi.SEND_PATH)
    public RestResponse<Void> send(Authentication authentication, @Valid @RequestBody Notification notice) {
        if (!(authentication instanceof ServiceCallAuthentication call) || call.getMode() != ServiceCallMode.SERVICE) {
            throw new AccessDeniedException("仅允许内部服务投递通知");
        }
        notifications.send(notice);
        return RestResponse.success();
    }

    @GetMapping(INBOX)
    public PageRestResponse<InboxVO> messages(
            @RequestParam(defaultValue = "1") @Min(1) int pageNo,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize
    ) {
        return PageRestResponse.of(inbox.page(pageNo, pageSize));
    }

    @GetMapping(INBOX + "/unread")
    public RestResponse<Long> unread() {
        return RestResponse.success(inbox.unread());
    }

    @PostMapping(INBOX + "/{id}/read")
    public RestResponse<Void> read(@PathVariable long id) {
        inbox.read(id);
        return RestResponse.success();
    }
}
