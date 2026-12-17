package com.github.zeng.alt.admin.query.api.dto;

import com.github.zeng.alt.domain.base.BasePage;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

/**
 * 用户分页请求，未知类型由 MVC 绑定边界校验。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class UserPageQuery extends BasePage {
    private String username;
    private String gender;
    private Long deptId;
    private Boolean enabled;

    @Override
    @Pattern(regexp = "(?i)^(?!password$).*", message = "不允许按密码排序")
    public String getSort() {
        return super.getSort();
    }
}
