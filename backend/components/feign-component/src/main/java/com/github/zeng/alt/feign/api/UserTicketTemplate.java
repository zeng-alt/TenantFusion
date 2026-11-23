package com.github.zeng.alt.feign.api;

import io.vavr.control.Either;

/**
 * 获取当前已验证用户的短期委托票据。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@FunctionalInterface
public interface UserTicketTemplate {
    Either<String, String> getUserTicket();
}
