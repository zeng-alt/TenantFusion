package com.github.zeng.alt.api.rest;

import lombok.Getter;
import lombok.Setter;
import org.springframework.data.domain.Page;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * @author zengJiaJun
 * @version 1.0
 * @since 2024年06月26日 19:30
 */
@Getter
@Setter
public class PageRestResponse<T> extends RestResponse<PageEntity<T>> {

    /** 将 Spring Data 从 0 开始的页码转换为接口从 1 开始的页码。 */
    public static <T> PageRestResponse<T> of(Page<T> page) {
        return of(page.getContent(), page.getTotalElements(), page.getSize(), page.getNumber() + 1);
    }

    public static <T> PageRestResponse<T> of(int pageSize, int pageNum) {
        final var response = new PageRestResponse<T>();
        final var entity = new PageEntity<T>();
        entity.setPageSize(pageSize);
        entity.setPageNum(pageNum);
        response.setData(entity);
        response.code(SUCCESS_CODE);
        return response;
    }

    public static <E> PageRestResponse<E> of(Collection<E> data, long totalCount, int pageSize, int pageNum) {
        return of(new ArrayList<>(data), totalCount, pageSize, pageNum);
    }

    public static <E> PageRestResponse<E> of(List<E> data, long totalCount, int pageSize, int pageNum) {
        final PageRestResponse<E> response = PageRestResponse.of(pageSize, pageNum);
        response.getData().setTotal(totalCount);
        response.getData().setPageData(data);
        return response;
    }
}
