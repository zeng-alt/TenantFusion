package com.github.zeng.alt.security.cookie;

import tools.jackson.databind.ObjectMapper;
import com.github.zeng.alt.security.core.web.support.LoginLogHandler;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;

/**
 * Cookie 登录失败处理器.
 * <p>
 * 登录失败时返回 JSON 格式的错误响应。
 *
 * @author zengJiaJun
 * @version 1.0
 * @since 2024年10月07日
 */
@RequiredArgsConstructor
public class CookieAuthenticationFailureHandler implements AuthenticationFailureHandler {

    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 保留手动构造的兼容入口；需要登录审计时请传入 ApplicationEventPublisher。
     */
    public CookieAuthenticationFailureHandler(ObjectMapper objectMapper) {
        this(objectMapper, event -> { });
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                        AuthenticationException exception) throws IOException {
        new LoginLogHandler(eventPublisher).failure(request, exception);

        ProblemDetail problemDetail = ProblemDetail.forStatus(600);
        problemDetail.setTitle(exception instanceof LockedException ? "账号已锁定" : "用户未登录或者cookie无效/过期");
        problemDetail.setDetail(exception.getMessage());
        problemDetail.setInstance(URI.create(request.getRequestURI()));

        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), problemDetail);
    }
}
