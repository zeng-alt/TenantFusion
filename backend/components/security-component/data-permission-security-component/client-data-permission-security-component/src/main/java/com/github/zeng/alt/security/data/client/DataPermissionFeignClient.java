package com.github.zeng.alt.security.data.client;

import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.feign.api.ServiceCall;
import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.security.data.remote.dto.DataPermissionDefinitionsCmd;
import com.github.zeng.alt.security.data.remote.DataPermissionRemoteApi;
import com.github.zeng.alt.security.data.remote.dto.DataPermissionScopeDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 查询使用真实用户票据，登记使用服务身份。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@FeignClient(name = "${security.data-permission.client.service-id:admin-application}",
        url = "${security.data-permission.client.base-url:}", contextId = "dataPermissions",
        configuration = DataPermissionFeignConfiguration.class)
public interface DataPermissionFeignClient {
    @ServiceCall(mode = ServiceCallMode.USER)
    @GetMapping(DataPermissionRemoteApi.RESOLVE_PATH)
    RestResponse<DataPermissionScopeDto> resolve(
            @RequestParam("tenant") String tenant,
            @RequestParam("resource") String resource,
            @RequestParam("permission") String permission
    );

    @ServiceCall(mode = ServiceCallMode.SERVICE)
    @PutMapping(DataPermissionRemoteApi.DEFINITIONS_PATH)
    RestResponse<Boolean> replace(@RequestBody DataPermissionDefinitionsCmd command);
}
