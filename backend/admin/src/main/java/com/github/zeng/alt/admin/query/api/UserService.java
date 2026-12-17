package com.github.zeng.alt.admin.query.api;

import com.github.zeng.alt.admin.domain.port.query.UserInfoDto;
import com.github.zeng.alt.admin.query.api.dto.CurrentUserDto;

/**
 * @author zengJiaJun
 * @since 2026年07月14日
 * @version 1.0
 */
public interface UserService {

    CurrentUserDto currentUser();

    UserInfoDto userInfo(Long userId, String username);
}
