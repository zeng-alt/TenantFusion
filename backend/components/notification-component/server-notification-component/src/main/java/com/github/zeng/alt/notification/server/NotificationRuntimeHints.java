package com.github.zeng.alt.notification.server;

import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

/**
 * 注册由宿主 Liquibase 清单引用的消息表脚本。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public class NotificationRuntimeHints implements RuntimeHintsRegistrar {
    @Override
    public void registerHints(RuntimeHints hints, ClassLoader classLoader) {
        hints.resources().registerPattern("db/notification/message.sql");
    }
}
