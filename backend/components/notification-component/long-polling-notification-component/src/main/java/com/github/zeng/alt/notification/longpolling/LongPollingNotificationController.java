package com.github.zeng.alt.notification.longpolling;

import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.notification.server.InboxChanges;
import com.github.zeng.alt.notification.server.InboxRecipient;
import com.github.zeng.alt.notification.server.NotificationController;
import com.github.zeng.alt.notification.server.NotificationPushVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.async.DeferredResult;

import java.time.Duration;

/**
 * 长轮询只等待当前账号的下一条消息，超时后允许客户端续订。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RestController
@RequiredArgsConstructor
public class LongPollingNotificationController {
    private final InboxChanges changes;
    private final Duration timeout;

    @GetMapping(NotificationController.INBOX + "/poll")
    public DeferredResult<RestResponse<NotificationPushVO>> poll() {
        final var recipient = InboxRecipient.current();
        final var result = new DeferredResult<RestResponse<NotificationPushVO>>(
                timeout.toMillis(), RestResponse.success());
        final var subscription = changes.subscribe(recipient).take(1)
                .subscribe(value -> result.setResult(RestResponse.success(value)), result::setErrorResult);
        result.onCompletion(subscription::dispose);
        result.onTimeout(subscription::dispose);
        result.onError(error -> subscription.dispose());
        return result;
    }
}
