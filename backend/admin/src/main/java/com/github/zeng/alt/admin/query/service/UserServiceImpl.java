package com.github.zeng.alt.admin.query.service;

import com.github.zeng.alt.admin.domain.command.handler.UserCommandHandler;
import com.github.zeng.alt.admin.domain.port.query.UserInfoDto;
import com.github.zeng.alt.admin.infrastructure.entity.User;
import com.github.zeng.alt.admin.infrastructure.entity.UserRole;
import com.github.zeng.alt.admin.infrastructure.repository.UserAvatarTemplate;
import com.github.zeng.alt.admin.infrastructure.repository.UserRepository;
import com.github.zeng.alt.admin.query.api.UserQueryService;
import com.github.zeng.alt.admin.query.api.UserService;
import com.github.zeng.alt.admin.query.api.dto.*;
import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.bean.BeanHelper;
import com.github.zeng.alt.security.abac.AbacAuthorize;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.security.core.properties.SecurityProperties;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Either;
import io.vavr.control.Try;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.BooleanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

/**
 * @author zengJiaJun
 * @since 2026年07月14日
 * @version 1.0
 */
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final UserQueryService userQueries;
    private final SecurityProperties securityProperties;
    private final UserAvatarTemplate avatars;
    private final UserCommandHandler commands;

    @Override
    public Either<String, String> updateAvatar(MultipartFile file) {
        final var current = UserContextHolder.getSecurityUser();
        if (current == null || !Objects.equals(current.getTenant(), TenantContextHolder.getTenantId())) {
            return Either.left("请在登录租户下修改本人的头像");
        }
        final long id = Long.parseLong(current.getId());
        return avatars.upload(id, file).map(key -> {
            final var previous = Try.of(() -> commands.replaceAvatar(id, key))
                    .onFailure(error -> avatars.delete(id, key)).get();
            previous.forEach(old -> avatars.delete(id, old));
            return avatars.url(key);
        });
    }

    @Override
    @Transactional(readOnly = true)
    public CurrentUserDto currentUser() {
        SecurityUser securityUser = UserContextHolder.getSecurityUser();

        if (securityUser == null || !StringUtils.hasText(securityUser.getId())) {
            throw new BaseException(11008, "当前用户未登录");
        }

        long userId;
        try {
            userId = Long.parseLong(securityUser.getId());
        } catch (NumberFormatException e) {
            throw new BaseException("用户id格式错误");
        }

        User user = userRepository.findById(userId)
                .getOrElseThrow(() -> new BaseException(11008, "用户不存在"));

        if (BooleanUtils.isFalse(user.getEnabled())) {
            throw new BaseException(11008, "用户已被禁用");
        }

        return convertToCurrentUserDto(user, securityUser);
    }

    @Override
    @Transactional(readOnly = true)
    @AbacAuthorize(permission = "user:info", name = "查询用户卡片")
    public UserInfoDto userInfo(Long userId, String username) {
        if (userId == null && !StringUtils.hasText(username)) {
            throw new BaseException("userId或username至少提供一个");
        }

        return userQueries.getInfo(userId, username)
                .getOrElseThrow(() -> new BaseException("用户不存在"));
    }

    private CurrentUserDto convertToCurrentUserDto(
            User user,
            SecurityUser securityUser
    ) {

        CurrentUserDto dto = BeanHelper.copyToObject(user, CurrentUserDto.class);
        dto.setTenant(securityUser.getTenant());

        ProfileDto profile = BeanHelper.copyToObject(
                user,
                ProfileDto.class
        );

        profile.setAvatar(avatars.url(user.getAvatar()));
        dto.setProfile(profile);

        List<UserRole> userRoles = Optional.ofNullable(user.getUserRoles())
                .orElse(Collections.emptyList());


        List<RoleDto> roles = userRoles.stream()
                .filter(Objects::nonNull)
                .map(UserRole::getRole)
                .filter(Objects::nonNull)
                .filter(role -> Boolean.TRUE.equals(role.getEnabled()))
                .map(role -> BeanHelper.copyToObject(role, RoleDto.class))
                .toList();

        dto.setRoles(roles);


        RoleDto currentRole = getCurrentRole(
                userRoles,
                securityUser
        );

        dto.setCurrentRole(currentRole);

        if (securityProperties.getAdmin().getId().equals(securityUser.getId())) {
            dto.setCurrentRole(BeanHelper.copyToObject(securityProperties.getAdmin(), RoleDto.class));
        }

        return dto;
    }

    private RoleDto getCurrentRole(
            List<UserRole> userRoles,
            SecurityUser securityUser
    ) {

        if (securityUser.getCurrentRole() == null) {
            return null;
        }

        String roleCode = securityUser
                .getCurrentRole()
                .getAuthority();

        if (!StringUtils.hasText(roleCode)) {
            return null;
        }


        RoleDto roleDto = userRoles.stream()
                .map(UserRole::getRole)
                .filter(Objects::nonNull)
                .filter(role -> roleCode.equals(role.getCode()))
                .findFirst()
                .map(role -> BeanHelper.copyToObject(role, RoleDto.class))
                .orElseThrow(() -> new BaseException(11008, "当前登录用户没有该角色【" + roleCode + "】"));

        if (BooleanUtils.isFalse(roleDto.getEnabled())) {
            throw new BaseException(11008, "当前登录用户的角色被禁用【" + roleDto.getName() + "->" + roleCode + "】");
        }

        return roleDto;
    }
}
