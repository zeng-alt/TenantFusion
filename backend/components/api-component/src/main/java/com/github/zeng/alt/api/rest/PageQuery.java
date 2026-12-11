package com.github.zeng.alt.api.rest;

import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * @author zengJiaJun
 * @version 1.0
 * @crateTime 2024年06月26日 19:22
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PageQuery implements Serializable {

	@Serial
	private static final long serialVersionUID = 1L;

	@Min(1)
	private int pageNo = 1;

	@Min(1)
	private int pageSize = 10;

	/** 新分页参数优先，调用方可提供原有参数或接口默认值。 */
	public static PageQuery withFallback(Integer pageNo, Integer pageSize, int fallbackPage, int fallbackSize) {
		return new PageQuery(pageNo == null ? fallbackPage : pageNo, pageSize == null ? fallbackSize : pageSize);
	}

	/** 返回当前请求在存储中的行偏移量。 */
	public long offset() {
		return offset(pageNo, pageSize);
	}

	/** 将对外从 1 开始的页码转换成分页存储使用的下标。 */
	public static int pageIndex(int pageNo) {
		return pageNo - 1;
	}

	/** 返回从 0 开始的行偏移量。 */
	public static long offset(int pageNo, int pageSize) {
		return (long) pageIndex(pageNo) * pageSize;
	}
}
