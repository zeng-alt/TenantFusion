package com.github.zeng.alt.feign.security;

import com.github.zeng.alt.feign.api.ServiceCallHeaders;
import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.api.ServiceCredentialDto;
import com.github.zeng.alt.feign.api.ServiceCredentialTemplate;
import io.vavr.control.Either;
import io.vavr.control.Option;
import io.vavr.control.Try;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;

/**
 * 从平台统一凭据记录解析服务身份，再校验模式、接口资源与用户票据。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
public class ServiceCallAuthenticationResolver {
    private final ServiceCredentialTemplate credentials;
    private final ServiceCallPolicy policy;
    private final ObjectProvider<UserTicketService> tickets;
    private final Environment environment;

    public Either<FailureDto, ContextDto> resolve(HttpServletRequest request) {
        final String client = request.getHeader(ServiceCallHeaders.CLIENT);
        final String key = request.getHeader(ServiceCallHeaders.KEY);
        final var mode = Try.of(() -> ServiceCallMode.valueOf(request.getHeader(ServiceCallHeaders.MODE))).toOption();
        if (!StringUtils.hasText(client) || !StringUtils.hasText(key) || mode.isEmpty()
                || !environment.getProperty("spring.application.name", "application")
                        .equals(request.getHeader(ServiceCallHeaders.TARGET))) {
            return Either.left(new FailureDto(false, "Invalid internal service credentials"));
        }
        return credentials.getDetail(client).mapLeft(message -> new FailureDto(false, message))
                .flatMap(found -> found.toEither(new FailureDto(false, "Unregistered service")))
                .filterOrElse(service -> service.enabled() && service.serviceId().equals(client)
                        && ServiceCredentialHelper.matches(service.credentialHash(), key),
                        ignored -> new FailureDto(false, "Invalid or disabled service credentials"))
                .flatMap(service -> context(service, mode.get(), request));
    }

    private Either<FailureDto, ContextDto> context(ServiceCredentialDto service, ServiceCallMode mode, HttpServletRequest request) {
        final var rule = policy.resolve(request).filter(candidate -> candidate.allows(service, request, mode));
        if (rule.isEmpty()) {
            return Either.left(new FailureDto(true, "Service call mode, scope or resource denied"));
        }
        if (mode == ServiceCallMode.SERVICE) {
            return Either.right(new ContextDto(new ServiceCallAuthentication(service, mode, Option.none(), Option.none()),
                    rule.get().tenant().apply(request)));
        }
        return Option.of(request.getHeader(ServiceCallHeaders.TICKET)).filter(StringUtils::hasText)
                .toEither("Missing user ticket").flatMap(ticket -> Option.of(tickets.getIfAvailable())
                        .toEither("User ticket store is not configured").flatMap(store -> store.resolve(ticket)))
                .map(context -> new ContextDto(new ServiceCallAuthentication(service, mode,
                        Option.of(context.user().toSecurityUser(context.activeTenant())),
                        Option.of(request.getHeader(ServiceCallHeaders.TICKET))), Option.of(context.activeTenant())))
                .mapLeft(message -> new FailureDto(false, message));
    }

    /**
     * 请求认证结果。
     *
     * @param authentication 已验证的调用身份
     * @param tenant 本次数据租户
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    public record ContextDto(
        ServiceCallAuthentication authentication,
        Option<String> tenant
    ) {
    }

    /**
     * 认证或权限失败。
     *
     * @param denied 是否已经认证但授权失败
     * @param message 失败原因
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    public record FailureDto(
        boolean denied,
        String message
    ) {
    }
}
