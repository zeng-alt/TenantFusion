package com.github.zeng.alt.security.data.column;

/**
 * 数据权限字段的业务语义。业务可用枚举或常量定义额外的字段编码。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@FunctionalInterface
public interface DataColumnType {
    String TENANT = "TENANT";
    String OWNER = "OWNER";
    String DEPARTMENT = "DEPARTMENT";

    /** 返回与实体字段声明一致的稳定编码。 */
    String code();
}
