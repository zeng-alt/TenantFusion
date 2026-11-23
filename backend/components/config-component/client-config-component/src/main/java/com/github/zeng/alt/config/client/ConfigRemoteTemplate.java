package com.github.zeng.alt.config.client;

import com.github.zeng.alt.config.ConfigException;
import com.github.zeng.alt.config.model.ConfigItemDTO;
import feign.Request;
import io.vavr.control.Try;
import java.util.List;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.util.StringUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * 配置服务 HTTP 边界；只接受成功的完整快照。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
public class ConfigRemoteTemplate {
    private final ConfigClientProperties properties;
    private final ObjectMapper mapper;
    private final ObjectProvider<ConfigFeignClient> clients;

    public List<ConfigItemDTO> getAll() {
        final JsonNode response = Try.of(() -> clients.getObject().fetch(
            properties.getAppCode(), options(properties.getRequestTimeoutMs())
        ))
                .mapTry(mapper::readTree)
                .getOrElseThrow(error -> new ConfigException("无法获取配置"));
        if (response == null || response.path("status").asInt() != 200 || !response.path("data").isArray()) {
            throw new ConfigException("配置服务没有返回成功的配置快照");
        }
        final List<ConfigItemDTO> items = Try.of(() -> mapper.convertValue(
            response.get("data"),
            new TypeReference<List<ConfigItemDTO>>() {}
        )).getOrElseThrow(error -> new ConfigException("配置快照格式错误"));
        if (items.stream().anyMatch(item -> item == null || !StringUtils.hasText(item.getDataId())
                || item.getContent() == null)) {
            throw new ConfigException("配置快照包含无效条目");
        }
        return List.copyOf(items);
    }

    /** 超时也会返回，由调用方再次获取全量快照，补偿断线期间的变更。 */
    public void awaitChanges() {
        clients.getObject().listen(properties.getAppCode(), properties.getLongPollTimeoutMs(),
                options(properties.getLongPollTimeoutMs() + properties.getRequestTimeoutMs()));
    }

    private Request.Options options(long readTimeoutMs) {
        return new Request.Options(properties.getConnectTimeoutMs(), TimeUnit.MILLISECONDS,
                readTimeoutMs, TimeUnit.MILLISECONDS, true);
    }
}
