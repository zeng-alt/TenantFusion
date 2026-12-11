package com.github.zeng.alt.security.data.remote;

/**
 * 数据权限客户端和服务端共用的内部协议路径。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class DataPermissionRemoteApi {
    public static final String RESOLVE_PATH = "/internal/data-permissions/scope";
    public static final String DEFINITIONS_PATH = "/internal/data-permissions/definitions";

    private DataPermissionRemoteApi() {
    }
}
