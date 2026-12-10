package com.github.zeng.alt.security.xss;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 两种 Web 栈共用的控制器错误响应。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
class XssProblemAdvice {
    @ExceptionHandler(XssInputException.class)
    ProblemDetail invalidInput(XssInputException exception) {
        return exception.getBody();
    }
}
