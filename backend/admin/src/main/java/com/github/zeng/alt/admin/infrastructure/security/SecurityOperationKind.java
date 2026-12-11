package com.github.zeng.alt.admin.infrastructure.security;

import org.springframework.modulith.NamedInterface;

/**
 * 业务权限目录支持的执行方式。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@NamedInterface("security")
public enum SecurityOperationKind {
    DATA,
    ABAC
}
