package com.github.zeng.alt.admin.query.service;

import app.tozzi.core.JPASearchCore;
import app.tozzi.model.input.JPASearchInput;
import app.tozzi.util.ReflectionUtils;
import com.github.zeng.alt.admin.domain.model.UserDetailDto;
import com.github.zeng.alt.admin.domain.model.UserDto;
import com.github.zeng.alt.admin.domain.model.UserInfoDto;
import com.github.zeng.alt.admin.domain.model.UserQuery;
import com.github.zeng.alt.admin.domain.model.UserSearchQuery;
import com.github.zeng.alt.admin.domain.port.UserQueryRepository;
import com.github.zeng.alt.admin.query.api.UserQueryService;
import com.github.zeng.alt.admin.query.api.dto.UserPageQuery;
import io.vavr.control.Either;
import io.vavr.control.Option;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 处理用户查询条件、排序和分页，通过领域端口读取授权范围内的数据。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class UserQueryServiceImpl implements UserQueryService {
    private final UserQueryRepository users;

    @Override
    public Either<String, Page<UserDto>> page(UserPageQuery query) {
        final var filter = new UserQuery(query.getUsername(), query.getGender(), query.getDeptId(), query.getEnabled());
        return Either.right(users.page(filter, query.toPage()));
    }

    @Override
    public Either<String, Option<UserDetailDto>> getDetail(Long id) {
        return users.findDetail(id);
    }

    @Override
    public Either<String, Option<UserInfoDto>> getInfo(Long id, String username) {
        return users.findInfo(id, username);
    }

    @Override
    public Either<String, Page<UserDto>> search(JPASearchInput input) {
        final var fields = ReflectionUtils.getAllSearchableFields(UserSearchQuery.class);
        final var pageable = JPASearchCore.loadSortAndPagination(input.getOptions(), fields, Map.of());
        if (pageable.getPageSize() > 100) {
            return Either.left("每页最多查询 100 条用户");
        }
        return users.search(input.getFilter(), pageable);
    }
}
