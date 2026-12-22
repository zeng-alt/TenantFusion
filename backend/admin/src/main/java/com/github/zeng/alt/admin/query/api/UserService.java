package com.github.zeng.alt.admin.query.api;

import com.github.zeng.alt.admin.domain.port.query.UserInfoDto;
import com.github.zeng.alt.admin.query.api.dto.CurrentUserDto;
import io.vavr.control.Either;
import org.springframework.web.multipart.MultipartFile;

/**
 * @author zengJiaJun
 * @since 2026年07月14日
 * @version 1.0
 */
public interface UserService {

    CurrentUserDto currentUser();

    /** 替换当前用户头像，返回可直接展示的临时地址。 */
    Either<String, String> updateAvatar(MultipartFile file);

    UserInfoDto userInfo(Long userId, String username);
}
