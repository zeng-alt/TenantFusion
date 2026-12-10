package com.github.zeng.alt.feign.client;

import com.github.zeng.alt.feign.api.ServiceCall;
import com.github.zeng.alt.feign.api.ServiceCallHeaders;
import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.api.ServiceCallProperties;
import feign.Feign;
import feign.RequestLine;
import feign.RequestTemplate;
import feign.Target;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * ServiceCallRequestInterceptorTest 的调用协议与安全边界回归。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class ServiceCallRequestInterceptorTest {
    @ServiceCall(mode = ServiceCallMode.SERVICE)
    interface Calls {
        @RequestLine("GET /service") String service();
        @ServiceCall(mode = ServiceCallMode.USER)
        @RequestLine("GET /user") String user();
    }

    @Test
    void classModeAndMethodOverrideUseOneProtocolAndRemoveOriginalJwt() {
        final var properties = properties();
        final var interceptor = new ServiceCallRequestInterceptor(properties, environment(), () -> io.vavr.control.Either.right("ticket"));
        final var service = request("service");
        service.header("Authorization", "Bearer external");
        service.header(ServiceCallHeaders.TICKET, "forged");
        interceptor.apply(service);
        assertThat(service.headers()).containsEntry(ServiceCallHeaders.MODE, java.util.List.of("SERVICE"));
        assertThat(service.headers()).doesNotContainKeys("Authorization", ServiceCallHeaders.TICKET);
        assertThat(service.headers()).containsEntry(ServiceCallHeaders.CLIENT, java.util.List.of("workflow"));
        final var user = request("user");
        interceptor.apply(user);
        assertThat(user.headers()).containsEntry(ServiceCallHeaders.MODE, java.util.List.of("USER"));
        assertThat(user.headers()).containsEntry(ServiceCallHeaders.TICKET, java.util.List.of("ticket"));
    }

    @Test
    void userCallNeverDowngradesWhenContextIsMissing() {
        final var interceptor = new ServiceCallRequestInterceptor(properties(), environment(), () -> io.vavr.control.Either.left("No user"));
        assertThatThrownBy(() -> interceptor.apply(request("user"))).isInstanceOf(IllegalStateException.class);
    }

    private RequestTemplate request(String method) {
        final var metadata = new feign.Contract.Default().parseAndValidateMetadata(Calls.class).stream()
                .filter(entry -> entry.method().getName().equals(method)).findFirst().orElseThrow();
        return new RequestTemplate().methodMetadata(metadata)
                .feignTarget(new Target.HardCodedTarget<>(Calls.class, "admin", "http://admin"));
    }

    private ServiceCallProperties properties() {
        final var properties = new ServiceCallProperties();
        properties.setSharedCredential("test-key");
        return properties;
    }

    private org.springframework.mock.env.MockEnvironment environment() {
        return new org.springframework.mock.env.MockEnvironment().withProperty("spring.application.name", "workflow");
    }
}
