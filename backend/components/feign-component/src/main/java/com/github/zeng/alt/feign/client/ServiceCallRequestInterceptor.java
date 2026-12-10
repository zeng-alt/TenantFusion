package com.github.zeng.alt.feign.client;

import com.github.zeng.alt.feign.api.ServiceCall;
import com.github.zeng.alt.feign.api.ServiceCallHeaders;
import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.api.ServiceCallProperties;
import com.github.zeng.alt.feign.api.UserTicketTemplate;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import io.vavr.control.Option;
import lombok.RequiredArgsConstructor;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.env.Environment;
import org.springframework.util.Assert;

/**
 * 使用应用名和本服务凭据发起内部调用，目标身份直接来自 Feign 服务名。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
public class ServiceCallRequestInterceptor implements RequestInterceptor, Ordered {
    private final ServiceCallProperties properties;
    private final Environment environment;
    private final UserTicketTemplate tickets;

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }

    @Override
    public void apply(RequestTemplate request) {
        final var declaration = Option.of(request.methodMetadata())
                .flatMap(metadata -> Option.of(AnnotatedElementUtils.findMergedAnnotation(metadata.method(), ServiceCall.class)))
                .orElse(() -> Option.of(request.feignTarget()).flatMap(target -> Option.of(
                        AnnotatedElementUtils.findMergedAnnotation(target.type(), ServiceCall.class))));
        if (declaration.isEmpty()) {
            return;
        }
        final String serviceId = environment.getRequiredProperty("spring.application.name");
        Assert.hasText(serviceId, "spring.application.name is required for service calls");
        final String credential = properties.getSharedCredential();
        Assert.hasText(credential, "feign.service.shared-credential is required for service calls");
        request.removeHeader("Authorization");
        request.removeHeader("X-Active-Tenant");
        request.removeHeader(ServiceCallHeaders.TICKET);
        replace(request, ServiceCallHeaders.CLIENT, serviceId);
        replace(request, ServiceCallHeaders.KEY, credential);
        replace(request, ServiceCallHeaders.TARGET, request.feignTarget().name());
        replace(request, ServiceCallHeaders.MODE, declaration.get().mode().name());
        if (declaration.get().mode() == ServiceCallMode.USER) {
            replace(request, ServiceCallHeaders.TICKET, tickets.getUserTicket()
                    .getOrElseThrow(message -> new IllegalStateException(message)));
        }
    }

    private void replace(RequestTemplate request, String name, String value) {
        request.removeHeader(name);
        request.header(name, value);
    }
}
