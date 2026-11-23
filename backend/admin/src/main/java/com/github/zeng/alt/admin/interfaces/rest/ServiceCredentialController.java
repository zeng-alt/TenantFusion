package com.github.zeng.alt.admin.interfaces.rest;

import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.feign.api.ServiceCall;
import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.api.ServiceCredentialCmd;
import com.github.zeng.alt.feign.api.ServiceCredentialTemplate;
import com.github.zeng.alt.feign.api.ServiceCredentialUpdateCmd;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台统一登记、授权、轮换和停用服务身份，权限边界由平台管理员拦截器提供。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RestController
@ConditionalOnProperty(prefix = "feign.service", name = "enabled", havingValue = "true", matchIfMissing = true)
@RequestMapping("/api/service-credentials")
@RequiredArgsConstructor
@ServiceCall(mode = ServiceCallMode.USER, scope = "service-credentials:manage")
public class ServiceCredentialController {
    private final ServiceCredentialTemplate credentials;

    @GetMapping
    public RestResponse<?> list() {
        return credentials.list().fold(RestResponse::fail, RestResponse::success);
    }

    @PostMapping
    public RestResponse<?> create(@Valid @RequestBody ServiceCredentialCmd command) {
        return credentials.create(command).fold(RestResponse::fail, RestResponse::success);
    }

    @PutMapping("/{serviceId}")
    public RestResponse<?> update(@PathVariable String serviceId, @Valid @RequestBody ServiceCredentialUpdateCmd command) {
        return credentials.update(serviceId, command).fold(RestResponse::fail, RestResponse::success);
    }

    @PostMapping("/{serviceId}/rotate")
    public RestResponse<?> rotate(@PathVariable String serviceId) {
        return credentials.rotate(serviceId).fold(RestResponse::fail, RestResponse::success);
    }

    @DeleteMapping("/{serviceId}")
    public RestResponse<?> delete(@PathVariable String serviceId) {
        return credentials.delete(serviceId).fold(RestResponse::fail, RestResponse::success);
    }
}
