package com.github.zeng.alt.admin.query.api.dto;

import com.github.zeng.alt.security.xss.XssMode;
import com.github.zeng.alt.security.xss.XssPolicy;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class PasswordDto {
    @NotBlank(message = "新密码不能为空")
    @XssPolicy(XssMode.STRUCTURED)
    private String newPassword;
    @NotBlank(message = "旧密码不能为空")
    @XssPolicy(XssMode.STRUCTURED)
    private String oldPassword;
}
