package com.github.zeng.alt.feign.security;

import com.github.zeng.alt.feign.api.ServiceCall;
import com.github.zeng.alt.feign.api.ServiceCredentialCmd;
import com.github.zeng.alt.feign.api.ServiceCredentialDto;
import com.github.zeng.alt.feign.api.ServiceCredentialSecretVO;
import com.github.zeng.alt.feign.api.ServiceCredentialUpdateCmd;
import com.github.zeng.alt.feign.api.ServiceCredentialVO;
import java.util.List;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

/**
 * 注册内部用户票据和模式注解所需的 Native Image 可达性。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public class ServiceCallRuntimeHints implements RuntimeHintsRegistrar {
    @Override
    public void registerHints(RuntimeHints hints, ClassLoader classLoader) {
        List.of(
            UserTicketRecord.class,
            UserIdentity.class,
            ServiceCredentialDto.class,
            ServiceCredentialVO.class,
            ServiceCredentialSecretVO.class,
            ServiceCredentialCmd.class,
            ServiceCredentialUpdateCmd.class
        ).forEach(type -> hints.reflection().registerType(type,
                MemberCategory.INVOKE_DECLARED_CONSTRUCTORS, MemberCategory.INVOKE_PUBLIC_METHODS));
        hints.reflection().registerType(ServiceCall.class, MemberCategory.INVOKE_PUBLIC_METHODS);
    }
}
