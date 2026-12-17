package com.github.zeng.alt.admin.domain.port.query;

import com.github.zeng.alt.domain.base.BasePage;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * 数据源下的租户分页条件，由 HTTP 入口完成校验。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
public class TenantPageQuery extends BasePage {
    @Size(max = 255)
    private String keyword = "";

    private Boolean enabled;

    @Size(max = 64)
    private String sourceId;

    public TenantPageQuery(String keyword, Boolean enabled, String sourceId, int pageNo, int pageSize) {
        this.keyword = keyword;
        this.enabled = enabled;
        this.sourceId = sourceId;
        setPageNo(pageNo);
        setPageSize(pageSize);
    }
}
