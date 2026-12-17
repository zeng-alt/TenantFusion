package com.github.zeng.alt.rest.apt.meta;

/**
 * 方法元模型 — 描述单个 CRUD 方法的信息
 *
 * @author zengJiaJun
 * @since 2026年05月28日
 * @version 1.0
 */
public enum MethodMeta {

    SEARCH("search", "GET", "/search", false),
    SEARCH_BODY("search", "POST", "/search", true),
    LIST("list", "GET", "", false),
    LIST_ALL("listAll", "GET", "/all", false),
    DETAIL("detail", "GET", "/{id:\\d+}", false),
    CREATE("create", "POST", "", true),
    UPDATE("update", "PUT", "/{id:\\d+}", true),
    PATCH("patch", "PATCH", "/{id:\\d+}", true),
    DELETE("delete", "DELETE", "/{ids}", false),
    SORT("sort", "PUT", "/sort", true),
    TREE("tree", "GET", "/tree", false),
    ;


    private final String methodName;
    private final String httpMethod;
    private final String routeSuffix;
    private final boolean hasRequestBody;

    MethodMeta(String methodName, String httpMethod, String routeSuffix, boolean hasRequestBody) {
        this.methodName = methodName;
        this.httpMethod = httpMethod;
        this.routeSuffix = routeSuffix;
        this.hasRequestBody = hasRequestBody;
    }

    public String getMethodName() {
        return methodName;
    }

    /** 供接口文档和操作日志共用的操作名称。 */
    public String summary(String entityName) {
        return switch (this) {
            case LIST -> "分页查询" + entityName + "列表";
            case LIST_ALL -> "条件查询所有" + entityName + "（不分页）";
            case DETAIL -> "获取" + entityName + "详情";
            case CREATE -> "新增" + entityName;
            case UPDATE -> "全量更新" + entityName;
            case PATCH -> "部分更新" + entityName;
            case DELETE -> "批量删除" + entityName;
            case SORT -> "批量重排序" + entityName;
            case SEARCH -> "搜索" + entityName + "（GET）";
            case SEARCH_BODY -> "搜索" + entityName + "（POST）";
            case TREE -> "获取" + entityName + "树";
        };
    }

    public String getHttpMethod() {
        return httpMethod;
    }

    public String getRouteSuffix() {
        return routeSuffix;
    }

    public boolean isHasRequestBody() {
        return hasRequestBody;
    }
}
