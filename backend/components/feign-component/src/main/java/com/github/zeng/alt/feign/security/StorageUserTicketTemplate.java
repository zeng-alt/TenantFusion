package com.github.zeng.alt.feign.security;

import com.github.zeng.alt.feign.api.ServiceCallProperties;
import com.github.zeng.alt.feign.api.VerifiedUserSession;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.storage.StorageTemplate;
import io.vavr.control.Either;
import io.vavr.control.Option;
import io.vavr.control.Try;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.databind.ObjectMapper;

/**
 * 通过 StorageTemplate 保存短期票据，并在每次解析时检查原登录会话。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
public class StorageUserTicketTemplate implements UserTicketService {
    private final ServiceCallProperties properties;
    private final StorageTemplate storage;
    private final ObjectMapper mapper;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    @Override
    public Either<String, String> getUserTicket() {
        final Authentication current = SecurityContextHolder.getContext().getAuthentication();
        if (current instanceof ServiceCallAuthentication call) {
            return call.getUserTicket().toEither("SERVICE calls have no user context")
                    .flatMap(ticket -> resolve(ticket).map(ignored -> ticket));
        }
        if (current == null || !current.isAuthenticated()
                || !(current.getPrincipal() instanceof SecurityUser user)
                || !(current.getDetails() instanceof VerifiedUserSession session)) {
            return Either.left("Only a verified JWT entry service can issue a USER ticket");
        }
        return issue(user, session);
    }

    @Override
    public Either<String, UserTicketRecord> resolve(String ticket) {
        return Try.of(() -> Option.of(storage.opsForString().get(properties.getTicketPrefix() + ticket, String.class))
                        .map(json -> mapper.readValue(json, UserTicketRecord.class)))
                .toEither().mapLeft(ignored -> "User ticket store is unavailable")
                .flatMap(found -> found.toEither("Invalid or expired user ticket"))
                .filterOrElse(context -> context.expiresAt().isAfter(clock.instant()), ignored -> "Expired user ticket")
                .flatMap(context -> Try.of(() -> Boolean.TRUE.equals(storage.opsForString().hasKey(context.sessionKey())))
                        .toEither().mapLeft(ignored -> "User session store is unavailable")
                        .filterOrElse(Boolean::booleanValue, ignored -> "User session has been revoked")
                        .map(ignored -> context));
    }

    private Either<String, String> issue(SecurityUser user, VerifiedUserSession session) {
        final var expiresAt = Stream.of(session.expiresAt(), clock.instant().plus(properties.getTicketTtl()))
                .min(Comparator.naturalOrder()).orElseThrow();
        if (!expiresAt.isAfter(clock.instant())) {
            return Either.left("User session has expired");
        }
        final var identity = new UserIdentity(user.getId(), user.getUsername(), user.getTenant(),
                user.getAuthorities().stream().map(authority -> authority.getAuthority()).collect(Collectors.toSet()),
                Option.of(user.getCurrentRole()).map(role -> role.getAuthority()).getOrElse(""), attributes(user));
        final var context = new UserTicketRecord(identity, Option.of(user.getActiveTenant()).getOrElse(user.getTenant()),
                session.cacheKey(), expiresAt);
        final byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        final String ticket = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        return Try.of(() -> {
            if (!Boolean.TRUE.equals(storage.opsForString().hasKey(session.cacheKey()))) {
                return Either.<String, String>left("User session has been revoked");
            }
            storage.opsForString().set(properties.getTicketPrefix() + ticket, mapper.writeValueAsString(context),
                    Duration.between(clock.instant(), expiresAt));
            return Either.<String, String>right(ticket);
        }).toEither().mapLeft(ignored -> "User ticket store is unavailable").flatMap(value -> value);
    }

    private Map<String, String> attributes(SecurityUser user) {
        final var attributes = new HashMap<String, String>();
        attributes.put("departmentLoaded", Boolean.toString(user.isIdentitySnapshotLoaded()));
        Option.of(user.getIdentityDepartmentId()).peek(id -> attributes.put("departmentId", id.toString()));
        return Map.copyOf(attributes);
    }
}
