package com.github.zeng.alt.feign.api;



/**
 * 仅在登记或轮换时返回一次的服务凭据。
 *
 * @param serviceId 服务名
 * @param credential 部署时注入服务的明文凭据
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record ServiceCredentialSecretVO(
    String serviceId,
    String credential
) {
    @Override
    public String toString() {
        return "ServiceCredentialSecretVO[credential=PROTECTED]";
    }
}
