package com.github.zeng.alt.admin.domain.port.query;

import com.github.zeng.alt.domain.base.BasePage;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 当前租户的数据权限目录查询。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DataPermissionCatalogQuery extends BasePage {
    @Size(max = 100)
    private String serviceId;

    @Size(max = 256)
    private String keyword;
}
