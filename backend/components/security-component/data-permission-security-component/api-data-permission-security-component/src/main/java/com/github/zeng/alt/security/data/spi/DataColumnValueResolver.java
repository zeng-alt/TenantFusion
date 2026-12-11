package com.github.zeng.alt.security.data.spi;

import com.github.zeng.alt.security.data.column.DataColumnFillContext;
import io.vavr.control.Option;

/**
 * 业务通过 Spring Bean 为一种数据权限列编码提供新增默认值。
 *
 * @param <T> 被填充属性的值类型
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface DataColumnValueResolver<T> {
    /** 返回与 {@code @DataColumn} 一致的字段编码。 */
    String columnType();

    /** 计算本次新增的默认值。没有适用值时返回空。 */
    Option<T> resolve(DataColumnFillContext context);
}
