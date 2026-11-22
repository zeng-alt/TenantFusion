package com.github.zeng.alt.admin.infrastructure.tenantstore;

import java.nio.file.Path;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 租户管理的本地凭据主密钥配置，密钥文件独立于租户数据库。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Data
@ConfigurationProperties(prefix = "alt.tenant.management")
public class TenantManagementProperties {
    private Path credentialKeyFile = Path.of("data", "tenant-datasource.key");
}
