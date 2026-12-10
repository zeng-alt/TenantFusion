package com.github.zeng.alt.security.xss.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 核对配置开关关闭 MVC 输入策略。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@AutoConfigureMockMvc
@SpringBootTest(classes = XssMvcTest.Configuration.class, properties = "security.xss.enabled=false")
class XssDisabledMvcTest {
    private final MockMvc mvc;

    @Autowired
    XssDisabledMvcTest(MockMvc mvc) {
        this.mvc = mvc;
    }

    @Test
    void preservesInputWhenDisabled() throws Exception {
        mvc.perform(post("/map").contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"<p>字面文本</p>"}
                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("<p>字面文本</p>"));
    }
}
