package com.github.zeng.alt.security.xss.reactive;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * 核对 WebFlux 响应式入口共用 XSS 配置开关。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@SpringBootTest(classes = XssWebFluxTest.Configuration.class, properties = {
        "spring.main.web-application-type=reactive", "security.xss.enabled=false"
})
class XssDisabledWebFluxTest {
    private final ApplicationContext context;

    @Autowired
    XssDisabledWebFluxTest(ApplicationContext context) {
        this.context = context;
    }

    @Test
    void preservesInputWhenDisabled() {
        final WebTestClient client = WebTestClient.bindToApplicationContext(context).build();

        client.post().uri("/map").contentType(MediaType.APPLICATION_JSON).bodyValue("""
                {"title":"<p>字面文本</p>"}
                """).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.title").isEqualTo("<p>字面文本</p>");
        client.get().uri("/search/{value}", "<p>").exchange().expectStatus().isOk();
    }
}
