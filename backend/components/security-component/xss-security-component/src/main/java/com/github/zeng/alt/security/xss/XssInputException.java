package com.github.zeng.alt.security.xss;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/**
 * 输入不符合声明的文本策略。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class XssInputException extends ErrorResponseException {
    public XssInputException(String field, String detail) {
        super(HttpStatus.BAD_REQUEST, problem(field, detail), null);
    }

    private static ProblemDetail problem(String field, String detail) {
        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
        problem.setTitle("请求内容无效");
        problem.setProperty("field", field);
        return problem;
    }
}
