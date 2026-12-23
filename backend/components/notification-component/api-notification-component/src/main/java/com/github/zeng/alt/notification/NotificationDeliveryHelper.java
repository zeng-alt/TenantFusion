package com.github.zeng.alt.notification;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 临时通知不发布到持久化事件日志，无事务时直接发送。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class NotificationDeliveryHelper {
    private NotificationDeliveryHelper() {
    }

    public static void afterCommit(Runnable delivery) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            delivery.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                delivery.run();
            }
        });
    }
}
