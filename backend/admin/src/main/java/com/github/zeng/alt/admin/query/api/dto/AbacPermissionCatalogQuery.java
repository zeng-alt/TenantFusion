package com.github.zeng.alt.admin.query.api.dto;

import com.github.zeng.alt.domain.base.BasePage;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 当前租户的 ABAC 权限目录查询。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AbacPermissionCatalogQuery extends BasePage {
    @Size(max = 100)
    private String serviceId;

    @Size(max = 256)
    private String keyword;
}
