package com.github.zeng.alt.admin.domain.model;

/**
 * 用户查询注解和链式查询模板共用的业务编码。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class UserDataPermission {
    public static final String RESOURCE = "user";
    public static final String LIST = "user:list";
    public static final String DETAIL = "user:detail";
    public static final String INFO = "user:info";
    public static final String SEARCH = "user:search";

    private UserDataPermission() {
    }
}
