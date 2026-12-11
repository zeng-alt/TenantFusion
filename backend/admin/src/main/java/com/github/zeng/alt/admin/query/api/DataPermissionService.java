package com.github.zeng.alt.admin.query.api;

import com.github.zeng.alt.admin.domain.model.DataPermissionCatalogQuery;
import com.github.zeng.alt.admin.domain.model.DataPermissionCatalogVO;
import com.github.zeng.alt.admin.domain.model.DataPermissionPageQuery;
import com.github.zeng.alt.admin.domain.model.DataPermissionRoleOptionsVO;
import com.github.zeng.alt.admin.domain.model.SecurityOperationVO;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionRuleCmd;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionRuleVO;
import io.vavr.control.Either;
import org.springframework.data.domain.Page;

import java.util.List;

/**
 * 提供当前租户的数据权限目录和规则管理。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface DataPermissionService {
    List<SecurityOperationVO> listPermissions();

    Page<DataPermissionCatalogVO> pagePermissions(DataPermissionCatalogQuery query);

    List<String> listPermissionServices();

    DataPermissionRoleOptionsVO roleOptions();

    Page<DataPermissionRuleVO> page(DataPermissionPageQuery query);

    Either<String, DataPermissionRuleVO> create(DataPermissionRuleCmd command);

    Either<String, DataPermissionRuleVO> update(Long id, DataPermissionRuleCmd command);

    Either<String, Boolean> delete(Long id);
}
