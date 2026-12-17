package com.github.zeng.alt.admin.domain.model.aggregate;

import io.vavr.control.Option;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证用户聚合根在本人修改密码时对原密码的约束。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class UserAccountTest {
    private final UserAccount account = UserAccount.create(
            new UserAccount.Details(Option.some("user"), Option.some(true), Option.none()), "original-hash"
    );

    @Test
    void verifiesTheOriginalPasswordBeforeCreatingTheNewHash() {
        assertThat(account.changePassword(hash -> false, () -> {
            throw new AssertionError("原密码未通过验证时不应生成新摘要");
        }).getLeft()).isEqualTo("原密码不正确!!");

        final var changed = account.changePassword("original-hash"::equals, () -> "new-hash").get();
        assertThat(changed.passwordHash()).isEqualTo(Option.some("new-hash"));
        assertThat(account.passwordHash()).isEqualTo(Option.some("original-hash"));
    }
}
