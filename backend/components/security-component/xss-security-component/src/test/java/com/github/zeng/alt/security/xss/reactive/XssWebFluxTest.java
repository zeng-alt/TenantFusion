package com.github.zeng.alt.security.xss.reactive;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.github.zeng.alt.security.xss.XssMode;
import com.github.zeng.alt.security.xss.XssPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 验证 WebFlux 请求使用与 MVC 相同的输入策略。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@SpringBootTest(classes = XssWebFluxTest.Configuration.class, properties = "spring.main.web-application-type=reactive")
class XssWebFluxTest {
    private final ApplicationContext context;
    private WebTestClient client;

    @Autowired
    XssWebFluxTest(ApplicationContext context) {
        this.context = context;
    }

    @BeforeEach
    void bind() {
        client = WebTestClient.bindToApplicationContext(context).build();
    }

    @Test
    void acceptsNestedJsonAndRejectsMarkupInUnannotatedStrings() {
        json("/map", """
                {"items":[{"title":"1 < 2 & 3"}]}
                """).expectStatus().isOk().expectBody()
                .jsonPath("$.items[0].title").isEqualTo("1 < 2 & 3");
        json("/map", """
                {"items":[{"title":"<p>标题</p>"}]}
                """).expectStatus().isBadRequest().expectBody()
                .jsonPath("$.field").isEqualTo("items[0].title");
    }

    @Test
    void appliesRecordAndEndpointAnnotationsBeforeBindingAndValidation() {
        json("/notice", """
                {"title":"通知","oldContent":"<p class='note'>正文</p>","xml":"<definitions />","footer":"<p>尾注</p>"}
                """).expectStatus().isOk().expectBody()
                .jsonPath("$.content").isEqualTo("<p>正文</p>")
                .jsonPath("$.xml").isEqualTo("<definitions />")
                .jsonPath("$.footer").isEqualTo("<p>尾注</p>");
        json("/notice", """
                {"title":"<p>通知</p>","content":"正文"}
                """).expectStatus().isBadRequest().expectBody()
                .jsonPath("$.field").isEqualTo("title");
        json("/notice", """
                {"title":"通知","content":"<iframe></iframe>"}
                """).expectStatus().isBadRequest();
    }

    @Test
    void sanitizesFluxItemsFromJsonArraysAndNdjson() {
        json("/stream", """
                [{"title":"甲","content":"<p class='note'>甲</p>"},{"title":"乙","content":"<em>乙</em>"}]
                """).expectStatus().isOk().expectBody()
                .jsonPath("$[0].content").isEqualTo("<p>甲</p>")
                .jsonPath("$[1].content").isEqualTo("<em>乙</em>");
        client.post().uri("/stream").contentType(MediaType.APPLICATION_NDJSON).bodyValue("""
                {"title":"甲","content":"<p class='note'>甲</p>"}
                {"title":"乙","content":"<em>乙</em>"}
                """).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$[0].content").isEqualTo("<p>甲</p>")
                .jsonPath("$[1].content").isEqualTo("<em>乙</em>");
        client.post().uri("/stream").contentType(MediaType.APPLICATION_NDJSON).bodyValue("""
                {"title":"甲","content":"<p>甲</p>"}
                {"title":"<p>乙</p>","content":"乙"}
                """).exchange().expectStatus().isBadRequest().expectBody()
                .jsonPath("$.field").isEqualTo("title");
    }

    @Test
    void checksTextQueryPathAndFormValues() {
        client.post().uri("/rich").contentType(MediaType.TEXT_PLAIN).bodyValue("<p class='note'>正文</p>")
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.content").isEqualTo("<p>正文</p>");
        client.get().uri(builder -> builder.path("/search/{value}").queryParam("keyword", "{keyword}")
                .build("sample", "<p>查询</p>"))
                .exchange().expectStatus().isBadRequest().expectBody().jsonPath("$.field").isEqualTo("keyword");
        client.get().uri("/search/{value}", "<p>")
                .exchange().expectStatus().isBadRequest().expectBody().jsonPath("$.field").isEqualTo("value");
        client.post().uri("/form").body(BodyInserters.fromFormData("keyword", "<p>表单</p>"))
                .exchange().expectStatus().isBadRequest().expectBody().jsonPath("$.field").isEqualTo("keyword");
        client.get().uri("/search/sample?flag").exchange().expectStatus().isOk();
        client.post().uri("/form").contentType(MediaType.APPLICATION_FORM_URLENCODED).bodyValue("flag&keyword=sample")
                .exchange().expectStatus().isOk();
    }

    @Test
    void protectsFunctionalJsonBinding() {
        json("/functional", """
                {"title":"通知","content":"<p class='note'>正文</p>"}
                """).expectStatus().isOk().expectBody().jsonPath("$.content").isEqualTo("<p>正文</p>");
        json("/functional", """
                {"title":"<p>通知</p>","content":"正文"}
                """).expectStatus().isBadRequest().expectBody().jsonPath("$.field").isEqualTo("title");
    }

    @Test
    void preservesNumericPrecisionWhenSanitizingMonoAndFluxBodies() {
        final String body = """
                {"amount":1234567890.1234567890123400,"content":"<p class='note'>正文</p>"}
                """;
        json("/precision", body).expectStatus().isOk().expectBody()
                .jsonPath("$.amount").isEqualTo("1234567890.1234567890123400")
                .jsonPath("$.content").isEqualTo("<p>正文</p>");
        client.post().uri("/precision-stream").contentType(MediaType.APPLICATION_NDJSON).bodyValue(body)
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$[0].amount").isEqualTo("1234567890.1234567890123400")
                .jsonPath("$[0].content").isEqualTo("<p>正文</p>");
    }

    @Test
    void rejectsTrailingTokensAndDuplicateKeysWithinStructuredJson() {
        json("/precision", """
                {"payload":{"label":"甲","label":"乙"}}
                """).expectStatus().isBadRequest().expectBody().jsonPath("$.field").isEqualTo("body");
        json("/map", """
                {"name":"甲"} {"name":"乙"}
                """).expectStatus().isBadRequest();
    }

    private WebTestClient.ResponseSpec json(String path, String body) {
        return client.post().uri(path).contentType(MediaType.APPLICATION_JSON).bodyValue(body).exchange();
    }

    @EnableAutoConfiguration
    @Import(TestController.class)
    static class Configuration {
        @Bean
        RouterFunction<ServerResponse> functionalRoutes() {
            return RouterFunctions.route().POST("/functional", request -> request.bodyToMono(NoticeCmd.class)
                    .flatMap(body -> ServerResponse.ok().bodyValue(body))).build();
        }
    }

    @RestController
    @XssPolicy(value = XssMode.RICH_TEXT, fields = "footer")
    static class TestController {
        @PostMapping("/map")
        Mono<Map<String, Object>> map(@RequestBody Mono<Map<String, Object>> body) {
            return body;
        }

        @PostMapping("/notice")
        @XssPolicy(value = XssMode.RICH_TEXT, fields = "title")
        Mono<NoticeCmd> notice(@Valid @RequestBody Mono<NoticeCmd> body) {
            return body;
        }

        @PostMapping("/stream")
        Mono<List<NoticeCmd>> stream(@RequestBody Flux<NoticeCmd> body) {
            return body.collectList();
        }

        @PostMapping("/precision")
        Mono<Map<String, String>> precision(@RequestBody Mono<PrecisionCmd> body) {
            return body.map(PrecisionCmd::result);
        }

        @PostMapping("/precision-stream")
        Mono<List<Map<String, String>>> precisionStream(@RequestBody Flux<PrecisionCmd> body) {
            return body.map(PrecisionCmd::result).collectList();
        }

        @PostMapping("/rich")
        Mono<Map<String, String>> rich(@RequestBody @XssPolicy(XssMode.RICH_TEXT) Mono<String> body) {
            return body.map(content -> Map.of("content", content));
        }

        @GetMapping("/search/{value}")
        Map<String, String> search(@PathVariable String value) {
            return Map.of("value", value);
        }

        @PostMapping("/form")
        Mono<String> form(ServerWebExchange exchange) {
            return exchange.getFormData().map(form -> form.getFirst("keyword"));
        }
    }

    record PrecisionCmd(
        BigDecimal amount,
        @XssPolicy(XssMode.RICH_TEXT) String content,
        @XssPolicy(XssMode.STRUCTURED) Map<String, Object> payload
    ) {
        Map<String, String> result() {
            return Map.of("amount", amount.toPlainString(), "content", content);
        }
    }

    record NoticeCmd(
            @XssPolicy(XssMode.PLAIN_TEXT) String title,
            @NotBlank @JsonAlias("oldContent") @XssPolicy(XssMode.RICH_TEXT) String content,
            @XssPolicy(XssMode.STRUCTURED) String xml,
            String footer
    ) {
    }
}
