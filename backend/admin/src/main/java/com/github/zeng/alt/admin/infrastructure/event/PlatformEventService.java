package com.github.zeng.alt.admin.infrastructure.event;

import com.github.zeng.alt.event.jdbc.EventDetailVO;
import com.github.zeng.alt.event.jdbc.EventKind;
import com.github.zeng.alt.event.jdbc.EventManagementService;
import com.github.zeng.alt.event.jdbc.EventPageQuery;
import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.event.jdbc.EventRecordVO;
import com.github.zeng.alt.event.jdbc.EventSourceVO;
import io.vavr.control.Either;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.NamedInterface;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * 平台事件管理门面，每次分页只访问一个明确的服务来源。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
@NamedInterface("event")
public class PlatformEventService {
    private final EventManagementService local;
    private final EventSourceVO source;
    private final EventRemoteTemplate remotes;
    private final EventManagementProperties properties;

    public List<EventServiceVO> listServices() {
        return Stream.concat(Stream.of(new EventServiceVO("local", "管理后台")), properties.getSources().entrySet()
                .stream().map(entry -> new EventServiceVO(entry.getKey(), entry.getValue().getName()))).toList();
    }

    public Either<String, EventSourceVO> getSource(String service) {
        return "local".equals(service) ? Either.right(source) : remotes.execute(service, client -> client.getSource());
    }

    public Either<String, PageRestResponse<EventRecordVO>> page(String service, EventPageQuery query) {
        return "local".equals(service) ? Either.right(local.page(query))
                : remotes.execute(service, client -> client.page(query));
    }

    public Either<String, Map<String, Long>> countByStatus(String service, EventPageQuery query) {
        return "local".equals(service) ? Either.right(local.countByStatus(query))
                : remotes.execute(service, client -> client.countByStatus(query));
    }

    public Either<String, EventDetailVO> getDetail(String service, EventKind kind, String id) {
        return "local".equals(service) ? local.getDetail(kind, id).toEither("事件记录不存在")
                : remotes.execute(service, client -> client.getDetail(kind, id));
    }

    public Either<String, Boolean> retry(String service, EventKind kind, String id) {
        return "local".equals(service) ? local.retry(kind, id)
                : remotes.execute(service, client -> client.retry(kind, id))
                        .flatMap(response -> response.isSuccess() ? Either.right(response.getData())
                                : Either.left(response.getTitle()));
    }
}
