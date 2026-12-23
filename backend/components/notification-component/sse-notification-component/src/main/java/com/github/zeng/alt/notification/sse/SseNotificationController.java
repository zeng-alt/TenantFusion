package com.github.zeng.alt.notification.sse;

import com.github.zeng.alt.notification.server.InboxChanges;
import com.github.zeng.alt.notification.server.InboxRecipient;
import com.github.zeng.alt.notification.server.NotificationController;
import io.reactivex.rxjava3.schedulers.Schedulers;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Duration;

/**
 * 连接建立时发送就绪提示，随后逐条推送当前用户的消息。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RestController
@RequiredArgsConstructor
public class SseNotificationController {
    private final InboxChanges changes;
    private final Duration timeout;

    @GetMapping(value = NotificationController.INBOX + "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter subscribe(HttpServletResponse response) {
        final var recipient = InboxRecipient.current();
        response.setHeader("X-Accel-Buffering", "no");
        response.setHeader("Cache-Control", "no-store");
        final var emitter = new SseEmitter(timeout.toMillis());
        final var subscription = changes.subscribe(recipient)
                .map(message -> SseEmitter.event().data(message, MediaType.APPLICATION_JSON))
                .startWithItem(SseEmitter.event().data("ready"))
                .observeOn(Schedulers.io())
                .subscribe(emitter::send, emitter::completeWithError);
        emitter.onCompletion(subscription::dispose);
        emitter.onTimeout(subscription::dispose);
        emitter.onError(error -> subscription.dispose());
        return emitter;
    }
}
