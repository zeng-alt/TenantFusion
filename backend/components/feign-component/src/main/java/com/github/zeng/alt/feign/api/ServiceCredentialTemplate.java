package com.github.zeng.alt.feign.api;

import io.vavr.control.Either;
import io.vavr.control.Option;
import java.util.List;

/**
 * 平台集中管理服务凭据、状态和授权，服务接收方读取同一份身份记录。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface ServiceCredentialTemplate {
    Either<String, Option<ServiceCredentialDto>> getDetail(String serviceId);
    Either<String, List<ServiceCredentialVO>> list();
    Either<String, ServiceCredentialSecretVO> create(ServiceCredentialCmd command);
    Either<String, ServiceCredentialVO> update(String serviceId, ServiceCredentialUpdateCmd command);
    Either<String, ServiceCredentialSecretVO> rotate(String serviceId);
    Either<String, Boolean> delete(String serviceId);
}
