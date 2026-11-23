package com.github.zeng.alt.feign.client;

import com.github.zeng.alt.feign.api.ServiceCall;
import com.github.zeng.alt.feign.api.ServiceCallHeaders;
import com.github.zeng.alt.feign.api.ServiceCallMode;
import feign.Client;
import feign.Request;
import feign.RequestInterceptor;
import feign.Response;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.cloud.openfeign.FeignAutoConfiguration;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.bind.annotation.GetMapping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * ServiceCallClientAutoConfigurationTest 的调用协议与安全边界回归。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class ServiceCallClientAutoConfigurationTest {
    @Test
    void installsProtocolAutomaticallyAndLeavesUnannotatedClientsUntouched() {
        final var sent = new AtomicReference<Request>();
        new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(
                FeignAutoConfiguration.class, ServiceCallClientAutoConfiguration.class))
                .withUserConfiguration(Application.class)
                .withBean(Client.class, () -> (request, options) -> {
                    sent.set(request);
                    return Response.builder().request(request).status(200).headers(Map.of())
                            .body("ok", java.nio.charset.StandardCharsets.UTF_8).build();
                })
                .withBean(RequestInterceptor.class, () -> request -> request.header("Authorization", "Bearer external"))
                .withPropertyValues("spring.application.name=workflow", "feign.service.credential=test-key")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(Calls.class).get()).isEqualTo("ok");
                    assertThat(sent.get().headers()).containsKey(ServiceCallHeaders.CLIENT).doesNotContainKey("Authorization");
                    assertThatThrownBy(() -> context.getBean(Calls.class).user()).isInstanceOf(IllegalStateException.class)
                            .hasMessageContaining("user ticket service");
                    assertThat(context.getBean(ExternalCalls.class).get()).isEqualTo("ok");
                    assertThat(sent.get().headers()).doesNotContainKey(ServiceCallHeaders.CLIENT).containsKey("Authorization");
                });
    }

    @Test
    void nativeHintsCoverCapabilityAndModeAnnotation() {
        final var hints = new org.springframework.aot.hint.RuntimeHints();
        new ServiceCallClientRuntimeHints().registerHints(hints, getClass().getClassLoader());
        assertThat(hints.reflection().getTypeHint(ServiceCallCapability.class)).isNotNull();
        assertThat(hints.reflection().getTypeHint(ServiceCall.class)).isNotNull();
    }

    @Configuration(proxyBeanMethods = false)
    @EnableFeignClients(clients = {Calls.class, ExternalCalls.class}, defaultConfiguration = DecoderConfiguration.class)
    static class Application { }

    @ServiceCall(mode = ServiceCallMode.SERVICE)
    @FeignClient(name = "admin", url = "http://admin")
    interface Calls {
        @GetMapping("/read") String get();
        @ServiceCall(mode = ServiceCallMode.USER)
        @GetMapping("/user") String user();
    }

    @FeignClient(name = "external", url = "http://external")
    interface ExternalCalls {
        @GetMapping("/read") String get();
    }

    static class DecoderConfiguration {
        @Bean feign.codec.Decoder decoder() { return new feign.codec.StringDecoder(); }
    }
}
