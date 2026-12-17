package com.github.zeng.alt.admin.domain.port.query;

import app.tozzi.model.input.JPASearchInput.RootFilter;
import io.vavr.control.Option;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * 查询当前授权范围内的用户列表、详情及用户卡片。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface UserQueryRepository {
    Page<UserDto> page(UserQuery query, Pageable pageable);

    Option<UserDetailDto> findDetail(Long id);

    Option<UserInfoDto> findInfo(Long id, String username);

    Page<UserDto> search(RootFilter filter, Pageable pageable);
}
