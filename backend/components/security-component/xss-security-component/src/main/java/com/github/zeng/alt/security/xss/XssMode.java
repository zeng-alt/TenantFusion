package com.github.zeng.alt.security.xss;

/**
 * HTTP 输入字段的处理策略。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public enum XssMode {
    PLAIN_TEXT,
    RICH_TEXT,
    STRUCTURED
}
