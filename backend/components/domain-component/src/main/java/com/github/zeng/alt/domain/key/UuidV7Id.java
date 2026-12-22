package com.github.zeng.alt.domain.key;

import org.hibernate.annotations.IdGeneratorType;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

/**
 * 在插入前生成 UUIDv7 主键。与 {@link jakarta.persistence.Id} 一起标注在字段或 getter 上，
 * 无需添加 {@code @GeneratedValue}。
 * <p>
 * 推荐使用 {@link java.util.UUID}，也支持 36 字符的标准字符串和 16 字节的 {@code byte[]}。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Documented
@IdGeneratorType(UuidV7IdGenerator.class)
@Retention(RUNTIME)
@Target({FIELD, METHOD})
public @interface UuidV7Id {
}
