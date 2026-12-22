package com.github.zeng.alt.admin.domain.port.repository;

import com.github.zeng.alt.admin.domain.model.aggregate.UserAccount;
import io.vavr.control.Option;

/**
 * 在当前租户的写入事务内保存和读取用户领域实体。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface UserAccountRepository {
    Option<UserAccount> findById(Long id);

    UserAccount save(UserAccount account);

    /** 只更新头像对象键，返回被替换的旧值。 */
    Option<String> replaceAvatar(Long id, String key);
}
