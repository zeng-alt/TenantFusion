package com.github.zeng.alt.security.data.core;

import com.github.zeng.alt.security.data.scope.DataPermissionScope;
import com.github.zeng.alt.security.data.scope.StandardDataPermissionScope;
import io.vavr.control.Option;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 按存储编码查找内置范围和业务贡献的范围策略。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class DataPermissionScopeRegistry {
    private static final Pattern CODE_PATTERN = Pattern.compile(DataPermissionScope.CODE_PATTERN);
    private final Map<String, DataPermissionScope> scopeByCode;

    public DataPermissionScopeRegistry(Stream<DataPermissionScope> customScopes) {
        scopeByCode = Stream.concat(Arrays.stream(StandardDataPermissionScope.values()), customScopes)
                .collect(Collectors.toUnmodifiableMap(scope -> {
                    final String code = scope.code();
                    if (code == null || !CODE_PATTERN.matcher(code).matches()) {
                        throw new IllegalArgumentException("Invalid data permission scope code: " + code);
                    }
                    return code;
                }, Function.identity()));
    }

    public Option<DataPermissionScope> find(String code) {
        return Option.of(scopeByCode.get(code));
    }
}
