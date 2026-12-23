package com.github.zeng.alt.security.core.web.config;

import com.github.zeng.alt.security.api.PasswordLoginHandler;
import com.github.zeng.alt.security.core.properties.PasswordLockoutProperties;
import com.github.zeng.alt.security.core.properties.UsernameLoginProperties;
import com.github.zeng.alt.security.core.web.SecurityBuilderCustomizer;
import com.github.zeng.alt.security.core.web.handler.DefaultLoginFailureHandler;
import com.github.zeng.alt.storage.GuavaCacheStringOperations;
import com.github.zeng.alt.storage.StorageTemplate;
import io.vavr.control.Option;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import tools.jackson.databind.ObjectMapper;

import java.util.stream.Stream;

/**
 * @author zengJiaJun
 * @version 1.0
 * @since 2024年09月29日 20:01
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableConfigurationProperties({UsernameLoginProperties.class, PasswordLockoutProperties.class})
public class LoginAutoConfiguration {

    /** 宿主规则按顺序先检查，默认锁定策略最后执行。 */
    @Bean
    @ConditionalOnMissingBean(AuthenticationProvider.class)
    @ConditionalOnProperty(name = "security.username-login.enabled", havingValue = "true", matchIfMissing = true)
    PasswordAuthenticationProvider passwordAuthenticationProvider(
            UserDetailsService users,
            PasswordEncoder encoder,
            ObjectProvider<PasswordLoginHandler> handlers,
            ObjectProvider<StorageTemplate> storage,
            PasswordLockoutProperties lockout
    ) {
        final var cache = Option.of(storage.getIfAvailable())
                .map(StorageTemplate::opsForString)
                .getOrElse(GuavaCacheStringOperations::new);
        return new PasswordAuthenticationProvider(
                users,
                encoder,
                Stream.concat(handlers.orderedStream(), Stream.of(new PasswordLockoutHandler(cache, lockout))).toList()
        );
    }

    @Bean
    @ConditionalOnProperty(name = "security.username-login.enabled", havingValue = "true")
    public SecurityBuilderCustomizer initiateLoginCustomizer() {
        return http -> http
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable);
    }

    @Bean
    @ConditionalOnMissingBean(AuthenticationFailureHandler.class)
    public AuthenticationFailureHandler loginFailureAuthenticationHandler(ObjectMapper objectMapper) {
        return new DefaultLoginFailureHandler(objectMapper);
    }

}
