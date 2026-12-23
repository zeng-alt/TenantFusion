package com.github.zeng.alt.notification.server;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

/**
 * 登录用户收件箱。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
public class InboxService {
    private final NotificationStore store;

    public Page<InboxVO> page(int pageNo, int pageSize) {
        return store.page(InboxRecipient.current(), PageRequest.of(pageNo - 1, pageSize));
    }

    public long unread() {
        return store.unread(InboxRecipient.current());
    }

    @Transactional(rollbackFor = Exception.class)
    public void read(long id) {
        store.read(InboxRecipient.current(), id);
    }
}
