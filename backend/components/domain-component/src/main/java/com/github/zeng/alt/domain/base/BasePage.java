package com.github.zeng.alt.domain.base;

import com.github.zeng.alt.api.rest.PageQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.io.Serial;

/**
 * @author zengJiaJun
 * @crateTime 2025年12月15日 13:59
 * @version 1.0
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class BasePage extends PageQuery {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(name = "排序字段", example = "id")
    private String sort = "id";

    @Schema(name = "排序方式", example = "desc")
    private String order = "desc";

    public BasePage() {
        setPageSize(20);
    }

    @Override
    @Max(100)
    public int getPageSize() {
        return super.getPageSize();
    }

    public Pageable toPage() {
        final var direction = Sort.Direction.fromOptionalString(order).orElse(Sort.Direction.DESC);
        return toPage(this, Sort.by(direction, sort));
    }

    public Pageable toPage(Sort sort) {
        return toPage(this, sort);
    }

    /** 保留查询对象的页码和每页数量，由调用方决定排序。 */
    public static Pageable toPage(PageQuery query, Sort sort) {
        return toPage(query.getPageNo(), query.getPageSize(), sort);
    }

    /** 使用调用方的页码和每页数量创建无排序的 Spring Data 分页。 */
    public static Pageable toPage(int pageNo, int pageSize) {
        return toPage(pageNo, pageSize, Sort.unsorted());
    }

    /** 使用调用方的页码、每页数量和排序创建 Spring Data 分页。 */
    public static Pageable toPage(int pageNo, int pageSize, Sort sort) {
        return PageRequest.of(PageQuery.pageIndex(pageNo), pageSize, sort);
    }
}
