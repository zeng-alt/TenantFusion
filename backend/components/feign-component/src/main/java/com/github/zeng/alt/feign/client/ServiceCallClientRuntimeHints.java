package com.github.zeng.alt.feign.client;

import com.github.zeng.alt.feign.api.ServiceCall;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

/**
 * 注册 Feign Capability 扩展调用及模式注解的 Native Image 可达性。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public class ServiceCallClientRuntimeHints implements RuntimeHintsRegistrar {
    @Override
    public void registerHints(RuntimeHints hints, ClassLoader classLoader) {
        hints.reflection().registerType(ServiceCallCapability.class, MemberCategory.INVOKE_PUBLIC_METHODS);
        hints.reflection().registerType(ServiceCall.class, MemberCategory.INVOKE_PUBLIC_METHODS);
    }
}
