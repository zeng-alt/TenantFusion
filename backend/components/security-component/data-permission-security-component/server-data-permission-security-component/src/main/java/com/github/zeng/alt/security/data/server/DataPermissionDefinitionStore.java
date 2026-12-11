package com.github.zeng.alt.security.data.server;

import com.github.zeng.alt.security.data.remote.dto.DataPermissionDefinitionDto;
import io.vavr.control.Either;

import java.util.List;

/**
 * 宿主业务在权限主表保存服务发布的查询定义。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@FunctionalInterface
public interface DataPermissionDefinitionStore {
    Either<String, Boolean> replace(String service, List<DataPermissionDefinitionDto> definitions);
}
