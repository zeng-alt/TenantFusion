package com.github.zeng.alt.feign.security;

import com.github.zeng.alt.feign.api.UserTicketTemplate;
import io.vavr.control.Either;

/**
 * 用户票据的签发、转发及可信解析扩展点。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface UserTicketService extends UserTicketTemplate {
    /** 从可信来源解析票据，并核对期限和原登录会话；失败不能退回 JWT 通道。 */
    Either<String, UserTicketRecord> resolve(String ticket);
}
