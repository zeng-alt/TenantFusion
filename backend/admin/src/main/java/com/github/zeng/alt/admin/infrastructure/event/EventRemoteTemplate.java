package com.github.zeng.alt.admin.infrastructure.event;

import com.github.zeng.alt.event.jdbc.EventManagementApi;
import io.vavr.control.Either;
import io.vavr.control.Option;
import io.vavr.control.Try;
import lombok.RequiredArgsConstructor;

import java.util.Map;
import java.util.function.Function;

/**
 * 对已配置的内部服务执行事件请求，远端故障保留为可见失败。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
public class EventRemoteTemplate {
    private final Map<String, EventManagementApi> clients;

    public <T> Either<String, T> execute(String source, Function<EventManagementApi, T> request) {
        return Option.of(clients.get(source)).toEither("未配置该事件服务")
                .flatMap(client -> Try.of(() -> request.apply(client)).toEither()
                        .mapLeft(failure -> "事件服务 " + source + " 请求失败，请确认服务可用且共享凭据一致"));
    }
}
