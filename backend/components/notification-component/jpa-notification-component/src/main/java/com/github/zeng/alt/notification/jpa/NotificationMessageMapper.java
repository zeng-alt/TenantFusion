package com.github.zeng.alt.notification.jpa;

import com.github.zeng.alt.notification.Notification;
import com.github.zeng.alt.notification.server.InboxVO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * 业务通知、消息实体和收件箱条目之间的转换。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Mapper
public interface NotificationMessageMapper {
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "tenantBy", source = "tenant")
    @Mapping(target = "sentAt", expression = "java(java.time.LocalDateTime.now())")
    @Mapping(target = "readAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "createdDate", ignore = true)
    @Mapping(target = "lastModifiedBy", ignore = true)
    @Mapping(target = "lastModifiedDate", ignore = true)
    NotificationMessageEntity toEntity(Notification notice);

    InboxVO toVO(NotificationMessageEntity row);
}
