package com.github.zeng.alt.admin.domain.port.query;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.github.zeng.alt.domain.base.BasePage;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 数据权限列表的筛选条件。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DataPermissionPageQuery extends BasePage {
    @JsonAlias("permission")
    @Size(max = 64)
    private String resource;

    @Size(max = 64)
    private String roleCode;

    @Size(max = 100)
    private String serviceId;

    @Size(max = 128)
    private String roleKeyword;
}
