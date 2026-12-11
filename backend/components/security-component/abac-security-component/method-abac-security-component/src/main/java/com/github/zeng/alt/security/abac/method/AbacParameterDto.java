package com.github.zeng.alt.security.abac.method;

/**
 * 方法参数名称与位置的关联。
 * @param name 位置编码
 * @param index 参数位置
 * @param schema 参数字段树
 * @param declaredName 可用的声明名，无法发现或与位置编码冲突时为空
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record AbacParameterDto(String name, int index, AbacFieldDto schema, String declaredName) {
    public AbacParameterDto(String name, int index, AbacFieldDto schema) {
        this(name, index, schema, "");
    }
}
