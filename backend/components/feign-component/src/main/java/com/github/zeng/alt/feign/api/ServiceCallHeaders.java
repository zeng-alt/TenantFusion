package com.github.zeng.alt.feign.api;



/**
 * 公共服务调用协议请求头。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class ServiceCallHeaders {
    public static final String CLIENT = "X-Service-Client";
    public static final String KEY = "X-Service-Key";
    public static final String TARGET = "X-Service-Target";
    public static final String MODE = "X-Service-Mode";
    public static final String TICKET = "X-Service-User-Ticket";

    private ServiceCallHeaders() {
    }
}
