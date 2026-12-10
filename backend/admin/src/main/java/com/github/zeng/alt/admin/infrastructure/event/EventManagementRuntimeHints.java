package com.github.zeng.alt.admin.infrastructure.event;

import com.github.zeng.alt.event.jdbc.EventManagementApi;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

/**
 * 配置化 Feign 事件客户端的原生代理提示。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public class EventManagementRuntimeHints implements RuntimeHintsRegistrar {
    @Override
    public void registerHints(RuntimeHints hints, ClassLoader classLoader) {
        hints.proxies().registerJdkProxy(EventManagementApi.class);
    }
}
