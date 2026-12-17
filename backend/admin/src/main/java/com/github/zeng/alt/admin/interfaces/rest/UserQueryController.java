package com.github.zeng.alt.admin.interfaces.rest;

import app.tozzi.model.input.JPASearchInput;
import com.github.zeng.alt.admin.domain.port.query.UserDetailDto;
import com.github.zeng.alt.admin.domain.port.query.UserDto;
import com.github.zeng.alt.admin.query.api.UserQueryService;
import com.github.zeng.alt.admin.query.api.dto.UserPageQuery;
import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.api.rest.RestResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户数据查询接口，保留既有列表和详情路径及返回包装。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RestController
@RequestMapping("/v1/user")
@RequiredArgsConstructor
public class UserQueryController {
    private final UserQueryService queries;

    @GetMapping
    public PageRestResponse<UserDto> page(@Valid @ModelAttribute UserPageQuery query) {
        return PageRestResponse.of(queries.page(query));
    }

    @GetMapping("/{id:\\d+}")
    public RestResponse<UserDetailDto> getDetail(@PathVariable Long id) {
        return queries.getDetail(id).fold(
                () -> RestResponse.fail("用户不存在"),
                RestResponse::success
        );
    }

    @PostMapping("/search")
    public PageRestResponse<UserDto> search(@Valid @RequestBody JPASearchInput input) {
        return PageRestResponse.of(queries.search(input).getOrElseThrow(AccessDeniedException::new));
    }
}
