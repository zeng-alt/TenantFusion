package com.github.zeng.alt.admin.domain.model.aggregate;

import io.vavr.control.Either;
import io.vavr.control.Option;

import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * 用户账户聚合根，统一维护账户属性、资料和密码。
 *
 * @param id 用户标识，新用户持久化前为空
 * @param details 用户名、部门和启用状态
 * @param passwordHash 存储的密码摘要
 * @param profile 本人可维护的资料
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record UserAccount(Option<Long> id, Details details, Option<String> passwordHash, Profile profile) {
    public static UserAccount create(Details details, String passwordHash) {
        return new UserAccount(Option.none(), details, Option.of(passwordHash),
                new Profile(Option.none(), Option.none(), Option.none()));
    }

    /** 未提交的字段沿用现有值。 */
    public UserAccount changeDetails(Details patch) {
        return new UserAccount(id, new Details(patch.username().orElse(details.username()),
                patch.enabled().orElse(details.enabled()), patch.deptId().orElse(details.deptId())), passwordHash, profile);
    }

    public UserAccount changeProfile(Profile patch) {
        return new UserAccount(id, details, passwordHash, new Profile(patch.nickName().orElse(profile.nickName()),
                patch.email().orElse(profile.email()), patch.gender().orElse(profile.gender())));
    }

    /** 管理员重置密码时直接替换密码摘要。 */
    public UserAccount resetPassword(String passwordHash) {
        return new UserAccount(id, details, Option.of(passwordHash), profile);
    }

    /** 本人修改密码前校验原密码，校验通过后才生成新摘要。 */
    public Either<String, UserAccount> changePassword(
            Predicate<String> matchesCurrentPassword, Supplier<String> newPasswordHash
    ) {
        return Option.when(matchesCurrentPassword.test(passwordHash.getOrNull()),
                () -> resetPassword(newPasswordHash.get())).toEither("原密码不正确!!");
    }

    public boolean isDisabled() {
        return details.enabled().contains(false);
    }

    @Override
    public String toString() {
        return "UserAccount[id=" + id + "]";
    }

    /**
     * 管理员可维护的账户属性。
     *
     * @param username 用户名
     * @param enabled 是否启用
     * @param deptId 所属部门
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    public record Details(Option<String> username, Option<Boolean> enabled, Option<Long> deptId) {
    }

    /**
     * 用户可自行维护的资料。
     *
     * @param nickName 昵称
     * @param email 邮箱
     * @param gender 性别
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    public record Profile(Option<String> nickName, Option<String> email, Option<String> gender) {
    }
}
