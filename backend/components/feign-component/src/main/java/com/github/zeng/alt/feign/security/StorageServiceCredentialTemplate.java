package com.github.zeng.alt.feign.security;

import com.github.zeng.alt.feign.api.ServiceCredentialCmd;
import com.github.zeng.alt.feign.api.ServiceCredentialDto;
import com.github.zeng.alt.feign.api.ServiceCredentialSecretVO;
import com.github.zeng.alt.feign.api.ServiceCredentialTemplate;
import com.github.zeng.alt.feign.api.ServiceCredentialUpdateCmd;
import com.github.zeng.alt.feign.api.ServiceCredentialVO;
import com.github.zeng.alt.storage.StorageTemplate;
import io.vavr.control.Either;
import io.vavr.control.Option;
import io.vavr.control.Try;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.ObjectMapper;

/**
 * 通过共享 Redis Hash 管理服务凭据，平台写入、业务服务只读，不在本地镜像服务清单。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
public class StorageServiceCredentialTemplate implements ServiceCredentialTemplate {
    public static final String STORAGE_KEY = "feign:service-credentials";
    private final StorageTemplate storage;
    private final ObjectMapper mapper;

    @Override
    public Either<String, Option<ServiceCredentialDto>> getDetail(String serviceId) {
        return Try.of(() -> Option.of(storage.opsForHash().<String>get(STORAGE_KEY, serviceId))
                        .map(json -> mapper.readValue(json, ServiceCredentialDto.class)))
                .toEither().mapLeft(ignored -> "统一服务凭据存储不可用");
    }

    @Override
    public Either<String, List<ServiceCredentialVO>> list() {
        return Try.of(() -> storage.opsForHash().entries(STORAGE_KEY).values().stream()
                        .map(json -> mapper.readValue((String) json, ServiceCredentialDto.class))
                        .sorted(Comparator.comparing(ServiceCredentialDto::serviceId))
                        .map(this::view).toList())
                .toEither().mapLeft(ignored -> "统一服务凭据存储不可用");
    }

    @Override
    public Either<String, ServiceCredentialSecretVO> create(ServiceCredentialCmd command) {
        return getDetail(command.serviceId()).flatMap(existing -> {
            if (existing.isDefined()) {
                return Either.left("服务已登记");
            }
            final String credential = ServiceCredentialHelper.generate();
            return save(new ServiceCredentialDto(command.serviceId(), ServiceCredentialHelper.hash(credential), true,
                    command.scopes(), command.resources())).map(saved -> new ServiceCredentialSecretVO(saved.serviceId(), credential));
        });
    }

    @Override
    public Either<String, ServiceCredentialVO> update(String serviceId, ServiceCredentialUpdateCmd command) {
        return getDetail(serviceId).flatMap(found -> found.toEither("服务未登记"))
                .flatMap(existing -> save(new ServiceCredentialDto(serviceId, existing.credentialHash(), command.enabled(),
                        command.scopes(), command.resources())))
                .map(this::view);
    }

    @Override
    public Either<String, ServiceCredentialSecretVO> rotate(String serviceId) {
        return getDetail(serviceId).flatMap(found -> found.toEither("服务未登记")).flatMap(existing -> {
            final String credential = ServiceCredentialHelper.generate();
            return save(new ServiceCredentialDto(serviceId, ServiceCredentialHelper.hash(credential), existing.enabled(),
                    existing.scopes(), existing.resources())).map(saved -> new ServiceCredentialSecretVO(serviceId, credential));
        });
    }

    @Override
    public Either<String, Boolean> delete(String serviceId) {
        return getDetail(serviceId).flatMap(found -> found.toEither("服务未登记"))
                .flatMap(existing -> Try.of(() -> storage.opsForHash().delete(STORAGE_KEY, new String[]{serviceId}))
                        .toEither().mapLeft(ignored -> "统一服务凭据存储不可用").map(deleted -> true));
    }

    private Either<String, ServiceCredentialDto> save(ServiceCredentialDto credential) {
        return Try.run(() -> storage.opsForHash().put(STORAGE_KEY, credential.serviceId(), mapper.writeValueAsString(credential)))
                .toEither().mapLeft(ignored -> "统一服务凭据存储不可用")
                .flatMap(ignored -> getDetail(credential.serviceId()))
                .flatMap(found -> found.filter(credential::equals).toEither("统一服务凭据未持久化，请配置共享存储"));
    }

    private ServiceCredentialVO view(ServiceCredentialDto credential) {
        return new ServiceCredentialVO(credential.serviceId(), credential.enabled(), credential.scopes(), credential.resources());
    }
}
