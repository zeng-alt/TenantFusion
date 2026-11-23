package com.github.zeng.alt.config.client;

import feign.Request;
import org.springframework.cloud.openfeign.FeignClient;
import com.github.zeng.alt.feign.api.ServiceCall;
import com.github.zeng.alt.feign.api.ServiceCallMode;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 配置拉取与长轮询的 Feign 声明，由客户端组件自动注册。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@ServiceCall(mode = ServiceCallMode.SERVICE)
@FeignClient(name = "${config.client.service-id:admin-application}", contextId = "businessConfig",
        url = "${config.client.server-addr:http://localhost:8085}", configuration = ConfigFeignConfiguration.class)
public interface ConfigFeignClient {
    @GetMapping("/api/config/fetch")
    String fetch(@RequestParam("appCode") String appCode, Request.Options options);

    @PostMapping("/api/config/listener")
    String listen(
        @RequestParam("appCode") String appCode,
        @RequestParam("listenTimeoutMs") long listenTimeoutMs,
        Request.Options options
    );
}
