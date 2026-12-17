package com.github.zeng.alt.admin.query.api.dto;

import com.github.zeng.alt.domain.base.BasePage;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 按选定方法权限检索授权策略。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AbacPolicyPageQuery extends BasePage {
    @NotBlank
    @Size(max = 100)
    private String serviceId;

    @NotBlank
    @Size(max = 128)
    private String permission;

    private Boolean preAuth;

    @Size(max = 256)
    private String keyword;

    @Override
    @Pattern(regexp = "id|preAuth|executionOrder")
    public String getSort() {
        return super.getSort();
    }

    @Override
    @Pattern(regexp = "asc|desc")
    public String getOrder() {
        return super.getOrder();
    }
}
