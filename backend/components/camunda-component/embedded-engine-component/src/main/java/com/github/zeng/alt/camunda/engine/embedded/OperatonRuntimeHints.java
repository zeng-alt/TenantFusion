package com.github.zeng.alt.camunda.engine.embedded;

import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;
import org.springframework.aot.hint.TypeReference;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.type.classreading.SimpleMetadataReaderFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.security.SecureRandom;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * 在 AOT 阶段从实际引入的 Operaton 版本提取反射入口，原生进程无需扫描类路径。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class OperatonRuntimeHints implements RuntimeHintsRegistrar {

    private static final String ENGINE = "org/operaton/bpm/engine/";
    private static final String JERSEY = "org/glassfish/jersey/";

    @Override
    public void registerHints(RuntimeHints hints, ClassLoader classLoader) {
        Stream.of(
                ENGINE + "db/**/*.sql", ENGINE + "product-info.properties", ENGINE + "impl/mapping/**/*.xml",
                ENGINE + "impl/bpmn/parser/*.xsd", ENGINE + "impl/cmmn/parser/*.xsd", "org/operaton/bpm/model/**/*.xsd",
                "org/apache/ibatis/builder/xml/*.dtd", "META-INF/resources/webjars/operaton/**", "operaton.cfg.xml",
                "META-INF/services/org.operaton.*", "META-INF/services/org.glassfish.jersey.*",
                "META-INF/services/org.glassfish.hk2.*", JERSEY + "internal/build.properties",
                "script/env/javascript/spin.js", "processes/**"
        ).forEach(hints.resources()::registerPattern);
        hints.proxies().registerJdkProxy(Connection.class);
        final var resolver = new PathMatchingResourcePatternResolver(classLoader);
        // BaseLogger 和 EnsureUtil 分别反射调用日志类的无参构造器和异常类的消息构造器。
        registerClasses(hints, resolver, Stream.of("org/operaton/**/*Logger", ENGINE + "**/*Exception"),
                MemberCategory.INVOKE_DECLARED_CONSTRUCTORS);
        // JUEL 根据方法名查找 currentUser、now、JSON 等函数，在引擎启动时就需要方法元数据。
        registerClasses(hints, resolver, Stream.of(ENGINE + "impl/el/*Functions", "org/operaton/spin/Spin"),
                MemberCategory.INVOKE_PUBLIC_METHODS, MemberCategory.INVOKE_DECLARED_METHODS);
        registerEngine(hints, resolver);
        registerRest(hints, resolver);
    }

    private void registerEngine(RuntimeHints hints, PathMatchingResourcePatternResolver resolver) {
        // MyBatis 按 XML 类型别名创建实体，OGNL 还会读取查询对象和父类中的属性。
        Stream.of(ArrayList.class, HashSet.class, ConcurrentHashMap.class).forEach(type -> hints.reflection()
                .registerType(type, MemberCategory.INVOKE_PUBLIC_CONSTRUCTORS, MemberCategory.INVOKE_PUBLIC_METHODS));
        registerClasses(hints, resolver, Stream.of(
                ENGINE + "impl/persistence/entity/**/*", ENGINE + "impl/history/event/*", ENGINE + "impl/db/**/*",
                ENGINE + "impl/**/*Entity", ENGINE + "impl/**/*Query*", ENGINE + "impl/*ReportImpl",
                ENGINE + "impl/util/ImmutablePair", ENGINE + "impl/variable/serializer/StringValueSerializer",
                ENGINE + "impl/core/**/*", ENGINE + "impl/pvm/process/*", ENGINE + "impl/pvm/delegate/*",
                ENGINE + "impl/cmmn/execution/*", ENGINE + "impl/cmmn/model/*", ENGINE + "impl/identity/Account",
                ENGINE + "impl/interceptor/*", ENGINE + "impl/variable/serializer/ValueFields",
                ENGINE + "impl/*ServiceImpl", ENGINE + "impl/scripting/engine/JuelScriptEngineFactory",
                ENGINE + "impl/pvm/runtime/PvmExecutionImpl", ENGINE + "impl/cfg/ProcessEngineConfigurationImpl",
                ENGINE + "impl/jobexecutor/JobExecutor", ENGINE + "history/*", ENGINE + "runtime/*",
                ENGINE + "repository/*", ENGINE + "task/*", ENGINE + "delegate/*", ENGINE + "query/*",
                ENGINE + "identity/*", ENGINE + "management/*", ENGINE + "batch/**/*", ENGINE + "externaltask/*",
                ENGINE + "authorization/Authorization", ENGINE + "filter/Filter", ENGINE + "ProcessEngine*",
                ENGINE + "variable/VariableMap", ENGINE + "variable/impl/VariableMapImpl",
                "org/operaton/bpm/dmn/engine/**/*Decision*", "org/operaton/spin/impl/json/jackson/format/*",
                "org/operaton/spin/plugin/impl/feel/integration/SpinValueMapper",
                "org/apache/ibatis/logging/slf4j/Slf4jImpl", "org/apache/ibatis/session/Configuration",
                "org/apache/ibatis/scripting/defaults/RawLanguageDriver",
                "org/apache/ibatis/scripting/xmltags/XMLLanguageDriver"
        ), MemberCategory.INVOKE_DECLARED_CONSTRUCTORS, MemberCategory.INVOKE_DECLARED_METHODS,
                MemberCategory.INVOKE_PUBLIC_METHODS, MemberCategory.ACCESS_DECLARED_FIELDS);
    }

    private void registerRest(RuntimeHints hints, PathMatchingResourcePatternResolver resolver) {
        // Operaton 的 CsrfPreventionFilter 按配置中的类名实例化随机数生成器。
        hints.reflection().registerType(SecureRandom.class, MemberCategory.INVOKE_PUBLIC_CONSTRUCTORS);
        // 引擎 REST 和 Webapp 由 Jersey/HK2 装配，不经过 Spring MVC 的控制器 AOT 处理器。
        Stream.of("internal", "server.internal", "server.spring")
                .forEach(name -> hints.resources()
                        .registerResourceBundle("org.glassfish.jersey." + name + ".localization"));
        registerClasses(hints, resolver, Stream.of(
                ENGINE + "rest/**/*", "org/operaton/bpm/webapp/impl/security/**/*",
                "org/operaton/bpm/webapp/impl/engine/EngineRestApplication",
                "org/operaton/bpm/spring/boot/starter/webapp/filter/*",
                JERSEY + "inject/hk2/*", JERSEY + "internal/inject/*", JERSEY + "innate/inject/*",
                JERSEY + "internal/JaxrsProviders", JERSEY + "spi/*Provider", JERSEY + "message/internal/*Provider*",
                JERSEY + "jackson/**/*Provider", JERSEY + "servlet/async/*ProviderImpl",
                JERSEY + "process/internal/RequestScope", JERSEY + "logging/LoggingFeatureAutoDiscoverable",
                JERSEY + "server/**/*AutoDiscoverable", JERSEY + "jackson/internal/JacksonAutoDiscoverable",
                JERSEY + "server/internal/RuntimeDelegateImpl", JERSEY + "server/ResourceConfig",
                JERSEY + "server/**/*Interceptor", JERSEY + "server/**/*Feature",
                JERSEY + "server/validation/internal/*", "org/glassfish/jaxb/core/v2/model/nav/ReflectionNavigator",
                JERSEY + "server/internal/monitoring/Monitoring*", JERSEY + "server/ChunkedResponseWriter",
                JERSEY + "server/internal/process/RequestProcessingContextReference",
                JERSEY + "server/model/Parameter$ServerParameterService",
                JERSEY + "server/wadl/**/*", JERSEY + "server/internal/process/*Factory",
                JERSEY + "jackson/JacksonFeature", JERSEY + "jackson/internal/**/*Mapper",
                JERSEY + "jackson/internal/JaxrsFeatureBag", JERSEY + "server/spring/*",
                JERSEY + "servlet/ServletContainer", JERSEY + "servlet/WebComponent$*",
                "com/sun/research/ws/wadl/*", "org/glassfish/hk2/internal/PerThreadContext",
                "org/jvnet/hk2/internal/DynamicConfigurationServiceImpl",
                "org/jvnet/hk2/internal/ServiceLocatorRuntimeImpl",
                "org/jvnet/hk2/spring/bridge/internal/*", "org/jvnet/hk2/external/generator/ServiceLocatorGeneratorImpl",
                "com/fasterxml/jackson/module/jakarta/xmlbind/**/*",
                "com/fasterxml/jackson/jakarta/rs/json/JacksonJsonProvider", "jakarta/xml/bind/annotation/W3CDomHandler",
                "com/fasterxml/jackson/databind/ext/Java7SupportImpl"
        ), MemberCategory.INVOKE_DECLARED_CONSTRUCTORS, MemberCategory.INVOKE_DECLARED_METHODS,
                MemberCategory.ACCESS_DECLARED_FIELDS);
    }

    private void registerClasses(RuntimeHints hints, PathMatchingResourcePatternResolver resolver,
                                 Stream<String> patterns, MemberCategory... categories) {
        final var readers = new SimpleMetadataReaderFactory(resolver);
        patterns.forEach(pattern -> {
            try {
                for (Resource resource : resolver.getResources("classpath*:" + pattern + ".class")) {
                    if ("package-info.class".equals(resource.getFilename())) {
                        continue;
                    }
                    final String name = readers.getMetadataReader(resource).getClassMetadata().getClassName();
                    hints.reflection().registerType(TypeReference.of(name), categories);
                }
            } catch (IOException exception) {
                throw new UncheckedIOException("无法读取原生镜像类型 " + pattern, exception);
            }
        });
    }
}
