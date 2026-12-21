package com.github.zeng.alt.doc;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * OpenApiFactory 行为回归测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class OpenApiFactoryTest {
    @Test
    void includesExternalDocumentation() {
        final var properties = new SpringDocProperties();
        final var docs = new ExternalDocsProperties();
        docs.setUrl("https://example.org/docs");
        docs.setDescription("接口说明");
        properties.setExternalDocs(docs);
        final var actual = new OpenApiFactory().build(properties).getExternalDocs();
        assertThat(actual.getUrl()).isEqualTo(docs.getUrl());
        assertThat(actual.getDescription()).isEqualTo(docs.getDescription());
    }
}
