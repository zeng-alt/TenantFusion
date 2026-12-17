package com.github.zeng.alt.admin.query.api;

import app.tozzi.model.input.JPASearchInput;
import com.github.zeng.alt.admin.domain.port.query.UserDetailDto;
import com.github.zeng.alt.admin.domain.port.query.UserDto;
import com.github.zeng.alt.admin.domain.port.query.UserInfoDto;
import com.github.zeng.alt.admin.query.api.dto.UserPageQuery;
import io.vavr.control.Either;
import io.vavr.control.Option;
import org.springframework.data.domain.Page;

/**
 * 用户业务读取入口；账号认证和写操作仍使用内部仓储。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface UserQueryService {
    Page<UserDto> page(UserPageQuery query);

    Option<UserDetailDto> getDetail(Long id);

    Option<UserInfoDto> getInfo(Long id, String username);

    Either<String, Page<UserDto>> search(JPASearchInput input);
}
