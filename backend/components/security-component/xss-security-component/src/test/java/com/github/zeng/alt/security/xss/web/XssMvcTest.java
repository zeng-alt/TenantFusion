package com.github.zeng.alt.security.xss.web;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonView;
import com.github.zeng.alt.security.xss.XssMode;
import com.github.zeng.alt.security.xss.XssPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerResponse;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 通过 MVC 请求绑定验证 XSS 策略。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@SpringBootTest(classes = XssMvcTest.Configuration.class)
@AutoConfigureMockMvc
class XssMvcTest {
    @EnableAutoConfiguration
    @Import(TestController.class)
    static class Configuration {
        @Bean
        RouterFunction<ServerResponse> functionalRoutes() {
            return RouterFunctions.route().POST("/functional", request ->
                    ServerResponse.ok().body(request.body(NoticeCmd.class))).build();
        }
    }

    private final MockMvc mvc;

    @Autowired
    XssMvcTest(MockMvc mvc) {
        this.mvc = mvc;
    }

    @Test
    void acceptsJsonAndPreservesOrdinaryText() throws Exception {
        json("/map", """
                {"name":"A & B","values":[1,true,{"text":"1 < 2"}]}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("A & B"))
                .andExpect(jsonPath("$.values[2].text").value("1 < 2"));
    }

    @Test
    void rejectsMarkupInUnannotatedNestedJson() throws Exception {
        json("/map", """
                {"items":[{"title":"<p>普通标题</p>"}]}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("items[0].title"));
        json("/map", """
                {"name":"</p>"}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("name"));
    }

    @Test
    void sanitizesAnnotatedRecordFieldAndPreservesStructuredValue() throws Exception {
        json("/record", """
                {"title":"通知","oldContent":"<p class='note'>正文 <strong>重点</strong></p>",
                 "xml":"<definitions />"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("<p>正文 <strong>重点</strong></p>"))
                .andExpect(jsonPath("$.xml").value("<definitions />"));
    }

    @Test
    void appliesMethodAndTypePoliciesToNamedFields() throws Exception {
        json("/scoped", """
                {"items":[{"description":"<p class='note'>正文</p>"}],"footer":"<p>尾注</p>"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].description").value("<p>正文</p>"))
                .andExpect(jsonPath("$.footer").value("<p>尾注</p>"));
        json("/scoped", """
                {"items":[{"title":"<p>标题</p>"}]}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("items[0].title"));
        json("/scoped", """
                {"items.description":"<p>不同字段</p>"}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("items.description"));
    }

    @Test
    void fieldPolicyOverridesMethodPolicyAndValidationFollowsSanitization() throws Exception {
        json("/record", """
                {"title":"<p>标题</p>","content":"正文","xml":"<definitions />"}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("title"));
        json("/record", """
                {"title":"标题","content":"<iframe></iframe>","xml":"<definitions />"}
                """)
                .andExpect(status().isBadRequest());
    }

    @Test
    void checksParametersAndRequestBodyText() throws Exception {
        mvc.perform(get("/text/{value}", "sample").param("keyword", "<p>查询</p>"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("keyword"));
        mvc.perform(get("/text/{value}", "<p>").param("keyword", "查找"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("value"));
        mvc.perform(post("/rich").contentType(MediaType.TEXT_PLAIN).content("<p class='note'>正文</p>"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("<p>正文</p>"));
    }

    @Test
    void protectsFunctionalMvcRoutes() throws Exception {
        json("/functional", """
                {"title":"<p>标题</p>","content":"正文","xml":"<definitions />"}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("title"));
        json("/functional", """
                {"title":"标题","content":"<p class='note'>正文</p>","xml":"<definitions />"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("<p>正文</p>"))
                .andExpect(jsonPath("$.xml").value("<definitions />"));
    }

    @Test
    void preservesNumericPrecisionAndJsonViewWhenSanitizing() throws Exception {
        json("/precision", """
                {"amount":1234567890.1234567890123400,"content":"<p class='note'>正文</p>","privateNote":"内部"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value("1234567890.1234567890123400"))
                .andExpect(jsonPath("$.content").value("<p>正文</p>"))
                .andExpect(jsonPath("$.privateBound").value(false));
    }

    @Test
    void rejectsTrailingTokensAndDuplicateKeysWithinStructuredJson() throws Exception {
        json("/precision", """
                {"payload":{"label":"甲","label":"乙"}}
                """).andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("body"));
        json("/map", """
                {"name":"甲"} {"name":"乙"}
                """).andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("body"));
    }

    private ResultActions json(String path, String content) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(content));
    }

    @RestController
    @XssPolicy(value = XssMode.RICH_TEXT, fields = "footer")
    static class TestController {
        @PostMapping("/map")
        Map<String, Object> map(@RequestBody Map<String, Object> body) {
            return body;
        }

        @PostMapping("/record")
        @XssPolicy(value = XssMode.RICH_TEXT, fields = "title")
        NoticeCmd notice(@Valid @RequestBody NoticeCmd body) {
            return body;
        }

        @PostMapping("/scoped")
        @XssPolicy(value = XssMode.RICH_TEXT, fields = "items.description")
        ScopedCmd scoped(@RequestBody ScopedCmd body) {
            return body;
        }

        @PostMapping("/precision")
        Map<String, Object> precision(@RequestBody @JsonView(PublicView.class) PrecisionCmd body) {
            return Map.of("amount", body.amount().toPlainString(), "content", body.content(),
                    "privateBound", body.privateNote() != null);
        }

        @PostMapping("/rich")
        Map<String, String> rich(@RequestBody @XssPolicy(XssMode.RICH_TEXT) String body) {
            return Map.of("content", body);
        }

        @GetMapping("/text/{value}")
        Map<String, String> text(@PathVariable String value, @RequestParam String keyword) {
            return Map.of("value", value, "keyword", keyword);
        }
    }

    interface PublicView {
    }

    interface PrivateView {
    }

    record PrecisionCmd(
        @JsonView(PublicView.class) BigDecimal amount,
        @JsonView(PublicView.class) @XssPolicy(XssMode.RICH_TEXT) String content,
        @JsonView(PublicView.class) @XssPolicy(XssMode.STRUCTURED) Map<String, Object> payload,
        @JsonView(PrivateView.class) String privateNote
    ) {
    }

    record NoticeCmd(
        @XssPolicy(XssMode.PLAIN_TEXT) String title,
        @NotBlank @JsonAlias("oldContent") @XssPolicy(XssMode.RICH_TEXT) String content,
        @XssPolicy(XssMode.STRUCTURED) String xml
    ) {
    }

    record ScopedCmd(List<SectionCmd> items, String footer) {
    }

    record SectionCmd(String title, String description) {
    }
}
