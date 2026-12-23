package com.github.zeng.alt.notification.remote;

import com.github.zeng.alt.feign.api.ServiceCallHeaders;
import com.github.zeng.alt.notification.Notification;
import com.github.zeng.alt.notification.NotificationApi;
import com.github.zeng.alt.notification.NotificationTemplate;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cloud.openfeign.FeignAutoConfiguration;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 用实际 HTTP 请求验证服务身份、租户传播和工作流事务边界。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class RemoteNotificationTest {
    @EnableTransactionManagement
    static class Transactions {
    }

    @Test
    void sendsWithServiceCredentialsOnlyAfterCommit() throws Exception {
        final var requests = new CopyOnWriteArrayList<List<String>>();
        final var server = notificationServer(requests);
        server.start();
        final var database = new EmbeddedDatabaseBuilder().setType(EmbeddedDatabaseType.H2)
                .generateUniqueName(true).build();
        try {
            final var manager = new DataSourceTransactionManager(database);
            new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(
                    FeignAutoConfiguration.class, JacksonAutoConfiguration.class,
                    HttpMessageConvertersAutoConfiguration.class, RemoteNotificationAutoConfiguration.class))
                    .withUserConfiguration(Transactions.class)
                    .withBean(DataSourceTransactionManager.class, () -> manager)
                    .withPropertyValues("spring.application.name=workflow-application",
                            "feign.service.shared-credential=test",
                            "alt.notification.remote.base-url=http://127.0.0.1:" + server.getAddress().getPort())
                    .run(context -> verifyDelivery(context.getBean(NotificationTemplate.class),
                            new TransactionTemplate(manager), requests));
        } finally {
            server.stop(0);
            database.shutdown();
        }
    }

    private HttpServer notificationServer(List<List<String>> requests) throws IOException {
        final var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(NotificationApi.SEND_PATH, exchange -> {
            final var headers = exchange.getRequestHeaders();
            requests.add(List.of(exchange.getRequestMethod(), exchange.getRequestURI().getQuery(),
                    headers.getFirst(ServiceCallHeaders.CLIENT), headers.getFirst(ServiceCallHeaders.TARGET),
                    headers.getFirst(ServiceCallHeaders.MODE), headers.getFirst(ServiceCallHeaders.KEY),
                    new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
            final byte[] body = "{\"status\":200}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        return server;
    }

    private void verifyDelivery(
            NotificationTemplate template, TransactionTemplate tx, List<List<String>> requests
    ) {
        final var notice = Notification.builder().tenant("tenant-a").recipient("alice")
                .category("assigned").subject("审批").referenceId("p1").dedupKey("t1").build();
        tx.executeWithoutResult(status -> {
            template.send(notice);
            status.setRollbackOnly();
        });
        tx.executeWithoutResult(status -> {
            template.send(notice);
            assertThat(requests).isEmpty();
        });
        assertThat(requests).singleElement().satisfies(request -> {
            assertThat(request).startsWith("POST", "tenant=tenant-a", "workflow-application",
                    "admin-application", "SERVICE", "test");
            assertThat(request.getLast()).contains("alice", "审批", "\"dedupKey\":\"t1\"", "\"persistent\":true");
        });
        final var transientNotice = notice.toBuilder().persistent(false).content("导出成功").build();
        tx.executeWithoutResult(status -> {
            template.send(transientNotice);
            status.setRollbackOnly();
        });
        tx.executeWithoutResult(status -> {
            template.send(transientNotice);
            assertThat(requests).hasSize(1);
        });
        assertThat(requests).hasSize(2);
        assertThat(requests.getLast().getLast()).contains("\"persistent\":false", "导出成功");
        template.send(transientNotice);
        assertThat(requests).hasSize(3);
    }
}
