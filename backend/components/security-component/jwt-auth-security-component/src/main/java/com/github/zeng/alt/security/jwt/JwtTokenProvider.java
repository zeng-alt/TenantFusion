package com.github.zeng.alt.security.jwt;

import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.github.zeng.alt.security.api.SecurityUser;
import com.nimbusds.jwt.SignedJWT;
import lombok.extern.apachecommons.CommonsLog;
import org.springframework.core.log.LogMessage;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.text.ParseException;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@CommonsLog
public class JwtTokenProvider {
    private static final String CLAIM_DEPARTMENT_ID = "departmentId";
    private static final String CLAIM_ID = "id";
    private static final String CLAIM_ROLES = "roles";
    private static final String CLAIM_CURRENT_ROLE = "currentRole";
    private static final String CLAIM_TENANT = "tenant";
    static final String CACHE_KEY_PREFIX = "jwt:token";
    static final String REFRESH_CACHE_KEY_PREFIX = "jwt:refresh";

    private final JwtProperties jwtProperties;
    private final JwtEncoder accessEncoder;
    private final JwtDecoder accessDecoder;
    private final JwtEncoder refreshEncoder;
    private final JwtDecoder refreshDecoder;

    public JwtTokenProvider(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;

        byte[] accessKeyBytes = Base64.getDecoder().decode(jwtProperties.getBase64Secret());
        SecretKey accessSecretKey = new SecretKeySpec(accessKeyBytes, "HmacSHA256");
        this.accessEncoder = new NimbusJwtEncoder(new ImmutableSecret<>(accessSecretKey));
        this.accessDecoder = NimbusJwtDecoder.withSecretKey(accessSecretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        String refreshSecretStr = jwtProperties.getBase64SecretRefresh();
        if (!StringUtils.hasText(refreshSecretStr)) {
            refreshSecretStr = jwtProperties.getBase64Secret();
        }
        byte[] refreshKeyBytes = Base64.getDecoder().decode(refreshSecretStr);
        SecretKey refreshSecretKey = new SecretKeySpec(refreshKeyBytes, "HmacSHA512");
        this.refreshEncoder = new NimbusJwtEncoder(new ImmutableSecret<>(refreshSecretKey));
        this.refreshDecoder = NimbusJwtDecoder.withSecretKey(refreshSecretKey)
                .macAlgorithm(MacAlgorithm.HS512)
                .build();
    }

    /** 签发携带身份快照的 Access Token，过期时间由 {@code expiration} 决定。 */
    public String createToken(SecurityUser user) {
        Instant now = Instant.now();

        List<String> roles = user.getRoles().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();

        JwtClaimsSet.Builder builder = JwtClaimsSet.builder()
                .id(UUID.randomUUID().toString().replace("-", ""))
                .subject(user.getUsername())
                .claim(CLAIM_ID, user.getId())
                .claim(CLAIM_ROLES, roles)
                .claim(CLAIM_TENANT, user.getTenant())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(jwtProperties.getExpiration()));
        if (user.getCurrentRole() != null) {
            builder.claim(CLAIM_CURRENT_ROLE, user.getCurrentRole().getAuthority());
        }
        if (user.getIdentityDepartmentId() != null) {
            builder.claim(CLAIM_DEPARTMENT_ID, user.getIdentityDepartmentId().toString());
        }
        JwtClaimsSet claims = builder.build();
        return accessEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    /** 签发携带账号标识的 Refresh Token，角色和账号状态在刷新时重新读取。 */
    public String createRefreshToken(SecurityUser user) {
        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .id(UUID.randomUUID().toString().replace("-", ""))
                .subject(user.getUsername())
                .claim(CLAIM_ID, user.getId())
                .claim(CLAIM_TENANT, user.getTenant())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(jwtProperties.getRememberMeExpiration()))
                .build();
        return refreshEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS512).build(), claims))
                .getTokenValue();
    }

    public enum TokenValidationResult {
        VALID, EXPIRED, INVALID
    }

    public record TokenParseResult(
            TokenValidationResult result,
            Jwt jwt
    ) {

        public static TokenParseResult valid(Jwt jwt) {
            return new TokenParseResult(
                    TokenValidationResult.VALID,
                    jwt
            );
        }

        public static TokenParseResult expired() {
            return new TokenParseResult(
                    TokenValidationResult.EXPIRED,
                    null
            );
        }

        public static TokenParseResult invalid() {
            return new TokenParseResult(
                    TokenValidationResult.INVALID,
                    null
            );
        }
    }

    /** 验证 Access Token 的签名和时间声明，区分已过期与其他校验失败，供过滤器选择后续流程。 */
    public TokenParseResult parseAccessToken(String token) {

        try {
            Jwt jwt = accessDecoder.decode(token);

            return TokenParseResult.valid(jwt);

        } catch (JwtValidationException e) {

            if (e.getMessage() != null
                    && e.getMessage().toLowerCase().contains("expired")) {

                return TokenParseResult.expired();
            }

            log.warn(LogMessage.format("JWT token 验证失败: %s", e.getMessage()));
            return TokenParseResult.invalid();

        } catch (JwtException e) {

            log.warn(LogMessage.format("JWT token 无效: %s", e.getMessage()));

            return TokenParseResult.invalid();
        }
    }

    /** 使用 Refresh Token 专用解码器验证签名及有效期，失败统一返回 {@code INVALID}。 */
    public TokenParseResult parseRefreshToken(String token) {
        try {
            Jwt jwt = refreshDecoder.decode(token);
            return TokenParseResult.valid(jwt);
        } catch (JwtException e) {
            log.warn(LogMessage.format("Refresh JWT token 无效: %s", e.getMessage()));
            return TokenParseResult.invalid();
        }
    }

    /** 验证 Refresh Token 自身的签名和有效期。会话是否已撤销由凭证缓存判断。 */
    public boolean validateRefreshToken(String token) {
        try {
            refreshDecoder.decode(token);
            return true;
        } catch (JwtException e) {
            log.warn(LogMessage.format("Refresh JWT token 无效: %s", e.getMessage()));
            return false;
        }
    }

    public Jwt getJwt(String token) {
        return accessDecoder.decode(token);
    }

    public Jwt getRefreshJwt(String token) {
        return refreshDecoder.decode(token);
    }

    /** 仅读取旧 Access Token 中的角色声明。该方法不验签，返回值只供刷新时与当前角色列表比对。 */
    public String getCurrentRoleFromExpiredToken(String token) {
        try {
            SignedJWT signedJWT = SignedJWT.parse(token);
            return signedJWT.getJWTClaimsSet().getStringClaim(CLAIM_CURRENT_ROLE);
        } catch (ParseException e) {
            return null;
        }
    }

    // ======================================Cache Key============================================

    /** 先验证 Access Token，再生成对应的会话键。验证失败时返回 {@code null}。 */
    public String getAccessCacheKey(String accessToken) {
        try {
            Jwt jwt = accessDecoder.decode(accessToken);
            return getAccessCacheKey(jwt);
        } catch (JwtException e) {
            return null;
        }
    }

    /** 使用已验证的 Access Token 声明生成会话键，供过滤器复用解码结果。 */
    public String getAccessCacheKey(Jwt jwt) {
        try {
            return getCacheKey(CACHE_KEY_PREFIX, jwt);
        } catch (JwtException e) {
            return null;
        }
    }

    public String getClaimTenant(Jwt jwt) {
        try {
            return jwt.getClaim(CLAIM_TENANT);
        } catch (JwtException e) {
            return null;
        }
    }

    /** 使用已验证的 Refresh Token 声明生成刷新会话键。 */
    public String getRefreshCacheKey(Jwt jwt) {
        try {
            return getCacheKey(REFRESH_CACHE_KEY_PREFIX, jwt);
        } catch (JwtException e) {
            return null;
        }
    }

    /** 先验证 Refresh Token，再生成对应的会话键。验证失败时返回 {@code null}。 */
    public String getRefreshCacheKey(String refreshToken) {
        try {
            Jwt jwt = refreshDecoder.decode(refreshToken);
            return getRefreshCacheKey(jwt);
        } catch (JwtException e) {
            return null;
        }
    }

    /** 返回当前租户下该用户的访问会话键前缀，供批量撤销使用。 */
    public String getAccessCachePrefix(String userId) {
        return getCacheKeyPrefix(CACHE_KEY_PREFIX, userId);
    }

    /** 返回当前租户下该用户的刷新会话键前缀，供批量撤销使用。 */
    public String getRefreshCachePrefix(String userId) {
        return getCacheKeyPrefix(REFRESH_CACHE_KEY_PREFIX, userId);
    }

    private String getCacheKeyPrefix(String prefix, String userId) {

        StringJoiner joiner = new StringJoiner(":");
        joiner.add(prefix);
        final String tenant = StringUtils.hasText(TenantContextHolder.getTenantId())
                ? TenantContextHolder.getTenantId() : UserContextHolder.getTenant();
        if (StringUtils.hasText(tenant)) {
            joiner.add(tenant);
        }
        if (StringUtils.hasText(userId)) {
            joiner.add(userId);
        } else {
            return null;
        }
        return joiner.toString();
    }

    /** 会话键由凭证类型及声明中的租户、用户 ID、{@code jti} 组成，按登录租户归属。 */
    private String getCacheKey(String prefix, Jwt jwt) {
        String tenant = jwt.getClaimAsString(CLAIM_TENANT);
        String userId = jwt.getClaimAsString(CLAIM_ID);
        StringJoiner joiner = new StringJoiner(":");
        joiner.add(prefix);
        if (StringUtils.hasText(tenant)) {
            joiner.add(tenant);
        }
        if (StringUtils.hasText(userId)) {
            joiner.add(userId);
        }
        String id = jwt.getId();
        if (StringUtils.hasText(id)) {
            joiner.add(id);
        }
        return joiner.toString();
    }

    /** 仅读取旧 Access Token 的声明来定位待清理的会话键。该方法不校验签名或有效期。 */
    public String getCacheKeyFromExpiredToken(String token) {
        try {
            SignedJWT signedJWT = SignedJWT.parse(token);
            String id = signedJWT.getJWTClaimsSet().getJWTID();
            String userId = signedJWT.getJWTClaimsSet().getStringClaim(CLAIM_ID);
            String tenant = signedJWT.getJWTClaimsSet().getStringClaim(CLAIM_TENANT);
            StringJoiner joiner = new StringJoiner(":");
            joiner.add(CACHE_KEY_PREFIX);
            if (StringUtils.hasText(tenant)) {
                joiner.add(tenant);
            }
            if (StringUtils.hasText(userId)) {
                joiner.add(userId);
            }
            if (StringUtils.hasText(id)) {
                joiner.add(id);
            }
            return joiner.toString();
        } catch (ParseException e) {
            return null;
        }
    }

    /**
     * 从已验证且会话仍有效的 Access Token 恢复身份。
     * 当前角色必须属于声明中的角色列表。缺少部门声明按无部门处理，仍标记身份快照已加载。
     */
    public SecurityUser getUserFromClaims(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList(CLAIM_ROLES);

        Set<GrantedAuthority> authorities =
                roles == null
                        ? Set.of()
                        : roles.stream()
                        .map(SimpleGrantedAuthority::new)
                        .collect(Collectors.toSet());
        final String currentRoleCode = jwt.getClaimAsString(CLAIM_CURRENT_ROLE);
        final GrantedAuthority currentRole = authorities.stream()
                .filter(role -> role.getAuthority().equalsIgnoreCase(currentRoleCode))
                .findFirst().orElse(null);

        final var user = new SecurityUser(
                jwt.getClaimAsString(CLAIM_ID),
                jwt.getSubject(),
                null,
                jwt.getClaimAsString(CLAIM_TENANT),
                null,
                null,
                true,
                true,
                true,
                true,
                authorities,
                currentRole,
                null
        );
        final String departmentId = jwt.getClaimAsString(CLAIM_DEPARTMENT_ID);
        user.setIdentityDepartment(departmentId == null ? null : Long.valueOf(departmentId));
        return user;
    }
}
