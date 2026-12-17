package com.github.zeng.alt.admin.query.api;

import com.github.zeng.alt.admin.domain.port.query.DataPermissionCatalogQuery;
import com.github.zeng.alt.admin.domain.port.query.DataPermissionCatalogVO;
import com.github.zeng.alt.admin.domain.port.query.DataPermissionPageQuery;
import com.github.zeng.alt.admin.domain.port.query.DataPermissionRoleOptionsVO;
import com.github.zeng.alt.admin.domain.port.query.SecurityOperationVO;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionMatrixVO;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionRuleVO;
import org.springframework.data.domain.Page;

import java.util.List;

/**
 * 提供当前租户的数据权限目录和规则查询。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface DataPermissionQueryService {
    List<SecurityOperationVO> listPermissions();

    Page<DataPermissionCatalogVO> pagePermissions(DataPermissionCatalogQuery query);

    List<String> listPermissionServices();

    DataPermissionRoleOptionsVO roleOptions();

    /** 按业务资源分页，每行包含该资源的角色授权。 */
    Page<DataPermissionMatrixVO> pageMatrix(DataPermissionCatalogQuery query);

    Page<DataPermissionRuleVO> page(DataPermissionPageQuery query);
}
