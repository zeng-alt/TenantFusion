package com.github.zeng.alt.admin.domain.command;

import com.github.zeng.alt.admin.domain.model.aggregate.UserAccount;

import java.util.Set;

/**
 * 新增后台用户并分配初始角色。
 *
 * @param details 新用户的账户属性
 * @param password 加密前的密码
 * @param roleIds 初始角色标识
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record CreateUserCmd(UserAccount.Details details, String password, Set<Long> roleIds) {
    public CreateUserCmd {
        roleIds = Set.copyOf(roleIds);
    }

    @Override
    public String toString() {
        return "CreateUserCmd";
    }
}
