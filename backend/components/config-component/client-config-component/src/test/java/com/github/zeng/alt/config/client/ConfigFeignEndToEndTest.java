package com.github.zeng.alt.config.client;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import feign.RequestInterceptor;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.Map;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import com.github.zeng.alt.config.ConfigSourceTemplate;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cloud.openfeign.FeignAutoConfiguration;
import org.springframework.cloud.openfeign.FeignClientFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 配置客户端自动装配的 Feign 调用及真实 HTTP 协议测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class ConfigFeignEndToEndTest {
    @TempDir
    Path directory;

    @Test
    void automaticallyRegistersFeignAndCallsTheInternalFetchAndListenEndpoints() throws Exception {
        final var pollCalls = new AtomicInteger();
        final var fetchQuery = new AtomicReference<String>();
        final var pollQuery = new AtomicReference<String>();
        final Map<String, List<String>> credentials = new ConcurrentHashMap<>();
        final HttpServer server = server(fetchQuery, pollQuery, pollCalls, credentials);
        final var inheritedCalls = new AtomicInteger();
        server.start();
        try {
            new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(
                FeignAutoConfiguration.class, ConfigClientAutoConfiguration.class
            )).withBean(RequestInterceptor.class, () -> template -> inheritedCalls.incrementAndGet())
                    .withPropertyValues("config.client.app-code=shop", "config.client.refresh-enabled=false",
                    "config.client.cache-dir=" + directory,
                    "spring.application.name=workflow",
                    "feign.service.shared-credential=test-key",
                    "config.client.server-addr=http://127.0.0.1:" + server.getAddress().getPort()).run(context -> {
                        assertThat(context).hasNotFailed();
                        final var remote = context.getBean(ConfigRemoteTemplate.class);
                        assertThat(remote.getAll().getFirst().getConfigId()).isEqualTo(4000000000L);
                        remote.awaitChanges();
                        assertThat(context.getBean(FeignClientFactory.class).getContextNames()).contains("businessConfig");
                        assertThat(fetchQuery.get()).isEqualTo("appCode=shop");
                        assertThat(pollCalls).hasValue(1);
                        assertThat(inheritedCalls).hasValue(0);
                        assertThat(credentials).containsEntry("fetch", List.of("workflow", "test-key", "null"))
                                .containsEntry("listener", List.of("workflow", "test-key", "null"));
                        assertThat(pollQuery.get()).isEqualTo("POST appCode=shop&listenTimeoutMs=30000");
                    });
        } finally {
            server.stop(0);
        }
    }

    private HttpServer server(
        AtomicReference<String> fetchQuery, AtomicReference<String> pollQuery, AtomicInteger pollCalls,
        Map<String, List<String>> credentials
    ) throws IOException {
        final HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/config/fetch", exchange -> {
            fetchQuery.set(exchange.getRequestURI().getQuery());
            credentials.put("fetch", credentials(exchange));
            respond(exchange, """
                    {"status":200,"data":[{"configId":"4000000000","dataId":"enabled","group":"payment",
                    "content":"true","format":"text","version":3,"appCode":"shop"}]}
                    """);
        });
        server.createContext("/api/config/listener", exchange -> {
            pollCalls.incrementAndGet();
            credentials.put("listener", credentials(exchange));
            pollQuery.set(exchange.getRequestMethod() + " " + exchange.getRequestURI().getQuery());
            respond(exchange, "[]");
        });
        return server;
    }

    private List<String> credentials(HttpExchange exchange) {
        return List.of(String.valueOf(exchange.getRequestHeaders().getFirst(com.github.zeng.alt.feign.api.ServiceCallHeaders.CLIENT)),
                String.valueOf(exchange.getRequestHeaders().getFirst(com.github.zeng.alt.feign.api.ServiceCallHeaders.KEY)),
                String.valueOf(exchange.getRequestHeaders().getFirst("Authorization")));
    }

    private void respond(HttpExchange exchange, String content) throws IOException {
        final byte[] body = content.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, body.length);
        try (final var output = exchange.getResponseBody()) {
            output.write(body);
        }
    }
}
