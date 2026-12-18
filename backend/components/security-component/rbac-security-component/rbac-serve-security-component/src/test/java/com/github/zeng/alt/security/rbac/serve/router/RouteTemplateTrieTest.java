package com.github.zeng.alt.security.rbac.serve.router;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 校验路由匹配在同一路径下按请求方法回退。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class RouteTemplateTrieTest {
    @Test
    void matchesVariableWhenExactPathOnlyAcceptsAnotherMethod() {
        final var trie = new RouteTemplateTrie();
        trie.insert("POST", "/items/search");
        trie.insert("GET", "/items/{key}");

        assertThat(trie.match("GET", "/items/search")).isEqualTo("/items/{key}");
        assertThat(trie.match("POST", "/items/search")).isEqualTo("/items/search");
        assertThat(trie.match("DELETE", "/items/search")).isNull();
        trie.insert("/items/search");
        assertThat(trie.match("GET", "/items/search")).isEqualTo("/items/search");
    }
}
