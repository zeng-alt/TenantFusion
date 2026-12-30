package com.github.zeng.alt.workflow.service.impl;

import com.github.zeng.alt.api.exception.BaseException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;
import org.springframework.context.annotation.ImportRuntimeHints;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

/**
 * 使用当前登录身份向 Admin 校验目标账号和部门。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@ImportRuntimeHints(WorkflowDirectory.RequestRuntimeHints.class)
public class WorkflowDirectory {
    private final RestClient admin;
    private final HttpServletRequest request;

    public WorkflowDirectory(Environment environment, HttpServletRequest request) {
        this.request = request;
        this.admin = RestClient.create(environment.getRequiredProperty("alt.tenant.remote.base-url"));
    }

    public String require(String kind, String value) {
        final String token = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (!StringUtils.hasText(value) || !StringUtils.hasText(token)) {
            throw new BaseException("请选择有效的参与者");
        }
        final var response = admin.get().uri("/v1/workflow-directory?kind={kind}", kind)
                .header(HttpHeaders.AUTHORIZATION, token)
                .header("X-Active-Tenant", WorkflowIdentity.tenant())
                .retrieve().body(JsonNode.class);
        if (response == null || !response.path("data").isArray()
                || response.path("data").valueStream().noneMatch(row -> value.equals(row.path("value").asString()))) {
            throw new BaseException("当前租户没有该参与者或账号已停用");
        }
        return value;
    }

    /** Spring 为单例服务中注入的当前请求创建 JDK 动态代理。 */
    static final class RequestRuntimeHints implements RuntimeHintsRegistrar {
        @Override
        public void registerHints(RuntimeHints hints, ClassLoader classLoader) {
            hints.proxies().registerJdkProxy(HttpServletRequest.class);
        }
    }
}
