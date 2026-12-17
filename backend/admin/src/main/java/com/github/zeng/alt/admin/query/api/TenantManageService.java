package com.github.zeng.alt.admin.query.api;

import com.github.zeng.alt.admin.domain.command.TenantCreateCmd;
import com.github.zeng.alt.admin.domain.command.TenantUpdateCmd;
import com.github.zeng.alt.admin.domain.port.query.TenantVO;
import com.github.zeng.alt.admin.domain.port.query.TenantPageQuery;
import io.vavr.control.Either;
import org.springframework.data.domain.Page;

/**
 * master 内置管理员的租户管理入口。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface TenantManageService {
    /** 查询启用及停用的未删除租户。 */
    Page<TenantVO> page(TenantPageQuery query);

    default Page<TenantVO> page(String keyword, Boolean enabled, int pageNo, int pageSize) {
        return page(new TenantPageQuery(keyword, enabled, null, pageNo, pageSize));
    }

    /** 创建行级隔离租户，标识不可重复使用。 */
    Either<String, TenantVO> create(TenantCreateCmd command);

    /** 更新基础资料和状态，保持原隔离路由。 */
    Either<String, TenantVO> update(String tenantId, TenantUpdateCmd command);

    /** 软删除已停用的普通租户，保留业务数据。 */
    Either<String, String> delete(String tenantId);
}
