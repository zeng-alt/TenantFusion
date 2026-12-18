package com.github.zeng.alt.security.cache;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 将授权缓存和登录凭证的失效操作推迟到事务提交后。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class TransactionHelper {
    private TransactionHelper() {
    }

    /** 无事务时直接执行，回滚时不执行。 */
    public static void afterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }
}
