package com.github.zeng.alt.admin.infrastructure.event;

import org.springframework.modulith.NamedInterface;
/**
 * 可供平台选择的事件来源。
 *
 * @param id 管理入口中的服务标识
 * @param name 显示名称
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@NamedInterface("event")
public record EventServiceVO(String id, String name) {
}
