package com.github.zeng.alt.admin.domain.command.handler;

import com.github.zeng.alt.admin.domain.command.CreateUserCmd;
import com.github.zeng.alt.admin.domain.command.PatchUserCmd;
import com.github.zeng.alt.admin.domain.model.aggregate.UserAccount;
import com.github.zeng.alt.admin.domain.port.repository.UserAccountRepository;
import com.github.zeng.alt.admin.domain.port.security.UserAccountSecurity;
import com.github.zeng.alt.admin.domain.port.security.UserResourceResolver;
import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.security.abac.AbacAuthorize;
import com.github.zeng.alt.security.api.AuthHelper;
import com.github.zeng.alt.security.api.UserContextHolder;
import io.vavr.control.Either;
import io.vavr.control.Option;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 在用户写入事务内管理账户、资料、密码和关联角色。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class UserCommandHandler {
    private static final String MISSING_USER = "用户不存在";
    private final UserAccountRepository users;
    private final UserRoleCommandHandler roles;
    private final UserAccountSecurity security;
    private final PasswordEncoder passwords;
    private final AuthHelper auth;

    @Transactional(rollbackFor = Exception.class)
    public void create(CreateUserCmd command) {
        final var account = UserAccount.create(command.details(), passwords.encode(command.password()));
        final var saved = users.save(account);
        roles.assignInitialRoles(saved.id().get(), command.roleIds());
    }

    @AbacAuthorize(permission = "user:update", name = "更新用户", resources = {UserResourceResolver.class})
    @Transactional(rollbackFor = Exception.class)
    public Either<String, Long> patchUser(Long id, PatchUserCmd dto) {
        if (auth.hasSuperUser(id)) {
            return Either.left("内置超级用户不能修改");
        }
        return users.findById(id).toEither(MISSING_USER).map(account -> {
            final var details = new UserAccount.Details(dto.username(), dto.enabled(), dto.deptId());
            final var saved = users.save(account.changeDetails(details));
            final boolean rolesChanged = dto.roleIds()
                    .map(ids -> ids.stream().filter(Objects::nonNull).collect(Collectors.toUnmodifiableSet()))
                    .map(ids -> roles.replaceRoles(id, ids)).getOrElse(false);
            final var before = account.details();
            final var after = saved.details();
            if (!before.username().equals(after.username()) || !before.enabled().equals(after.enabled())) {
                security.revokeSessions(List.of(id));
                return id;
            }
            if (rolesChanged || !before.deptId().equals(after.deptId())) {
                security.invalidateIdentity(List.of(id));
            }
            return id;
        });
    }

    @Transactional(rollbackFor = Exception.class)
    public Either<String, Long> resetPassword(Long id, String password) {
        if (auth.hasSuperUser(id)) {
            return Either.left("内置超级用户不能修改密码");
        }
        return users.findById(id).toEither(MISSING_USER)
                .map(account -> users.save(account.resetPassword(passwords.encode(password))).id().get());
    }

    @Transactional(rollbackFor = Exception.class)
    public Either<String, Long> patchProfile(Long id, UserAccount.Profile profile) {
        if (!Objects.equals(String.valueOf(id), UserContextHolder.getId())) {
            return Either.left("当前用户不能修改【" + id + "】的用户信息");
        }
        return users.findById(id).toEither(MISSING_USER)
                .map(account -> users.save(account.changeProfile(profile)).id().get());
    }

    /** 仅在替换对象键时开启事务，上传与旧文件清理在事务外执行。 */
    @Transactional(rollbackFor = Exception.class)
    public Option<String> replaceAvatar(Long id, String key) {
        return users.replaceAvatar(id, key);
    }

    @Transactional(rollbackFor = Exception.class)
    public void changePassword(String oldPassword, String newPassword) {
        final long id = Long.parseLong(Objects.requireNonNull(UserContextHolder.getId()));
        final var account = users.findById(id).getOrElseThrow(() -> new BaseException("当前用户不存在"));
        final var changed = account.changePassword(hash -> passwords.matches(oldPassword, hash),
                () -> passwords.encode(newPassword)).getOrElseThrow(message -> new BaseException(message));
        users.save(changed);
    }
}
