description = "admin-application"

plugins {
    id("java")
    id("org.springframework.boot")
    id("org.hibernate.orm")
    id("org.graalvm.buildtools.native")
}

// Native executables cannot generate Hibernate lazy-loading proxies at runtime.
hibernate {
    enhancement {}
}

graalvmNative {
    binaries {
        named("main") {
            javaLauncher.set(javaToolchains.launcherFor {
                languageVersion.set(JavaLanguageVersion.of(25))
                vendor.set(JvmVendorSpec.GRAAL_VM)
            })
            buildArgs.addAll(
                "-H:+ReportExceptionStackTraces", // 打印完整异常堆栈
                "-H:-CheckToolchain",
                "--no-fallback",
                "--report-unsupported-elements-at-runtime",
                "--install-exit-handlers",
                "--enable-url-protocols=http,https",
                "-Dfile.encoding=UTF-8",
                "-Duser.country=CN",
                "-Duser.language=zh",
                "-H:+AddAllCharsets",
                // 日志与 Netty 分配器持有运行时状态，不能被 Netty 的包级 build_time 元数据提前初始化。
                "--initialize-at-run-time=io.netty,org.slf4j,ch.qos.logback,org.apache.commons.logging.LogFactory",
            )
        }
    }
    metadataRepository {
        enabled.set(true)
        val metadataVersion = rootProject.libs.versions.graalvm.metadata.get()
        version.set(metadataVersion)
        uri(
            "https://repo.maven.apache.org/maven2/org/graalvm/buildtools/graalvm-reachability-metadata/"
                    + "$metadataVersion/graalvm-reachability-metadata-$metadataVersion-repository.zip"
        )
        // 未测试的 Netty 4.2.19 会回退到 Netty 5 alpha 元数据；选择对应的稳定元数据。
        moduleToConfigVersion.put("io.netty:netty-common", "4.2.1.Final")
        moduleToConfigVersion.put("io.netty:netty-transport", "4.2.1.Final")
        moduleToConfigVersion.put("io.netty:netty-resolver", "4.1.80.Final")
        moduleToConfigVersion.put("io.netty:netty-codec", "4.1.105.Final")
    }
}

tasks.named<org.springframework.boot.gradle.tasks.bundling.BootJar>("bootJar") {
    outputs.upToDateWhen { false }
}

tasks.named<org.springframework.boot.gradle.tasks.run.BootRun>("bootRun") {
    System.getProperty("spring.profiles.active")?.let { systemProperty("spring.profiles.active", it) }
}

val activeProfile = project.findProperty("profiles.active") as? String ?: "dev"

dependencies {
    implementation(project(":backend:components:feign-component"))
    testImplementation("org.springframework.boot:spring-boot-web-server")

    implementation("org.springframework.boot:spring-boot-starter-actuator")
    //    if (activeProfile != "prod") {
        implementation("org.liquibase:liquibase-core")
//    }
    runtimeOnly(libs.postgresql)
    runtimeOnly(libs.h2)
    developmentOnly("org.springframework.boot:spring-boot-h2console")
    implementation(project(":backend:components:rest-component:rest-annotation-component"))
    implementation(project(":backend:components:core-component"))
    implementation(project(":backend:components:domain-component"))
    implementation(project(":backend:components:config-component:jdbc-config-component"))
    implementation(project(":backend:components:config-component:client-config-component"))
//    implementation(project(":backend:components:i18n-component"))
//    implementation(project(":backend:components:storage-component:spring-cache-storage-component"))
    implementation(project(":backend:components:storage-component:redisson-storage-component"))
    implementation(project(":backend:components:lock-component:database-lock-component"))
    // 多租户：接 row 模块即可，core 与 api 由它以 api(...) 传递进来。
    // 需要模式级/库级/表级隔离时，再各自加对应模块（schema/database/table + h2/pg 方言）。
    implementation(project(":backend:components:tenant-component:row-tenant-component"))
    // 租户库直连：独立物理租户库（main_tenant 唯一真相源）+ 本地元数据端点（给 workflow 的 remote 读）
    implementation(project(":backend:components:tenant-component:local-tenant-component"))
    // 混合模式：逐租户读 main_tenant.isolation_mode 决定四档隔离（需要下面四个策略模块支撑）
    implementation(project(":backend:components:tenant-component:hybrid-tenant-component"))
    implementation(project(":backend:components:tenant-component:schema-tenant-component"))
    implementation(project(":backend:components:tenant-component:database-tenant-component"))
    implementation(project(":backend:components:tenant-component:table-tenant-component"))
    // 租户方言：h2（dev）/ pg（prod），PG 优先（需要强制指定时自行注册 TenantDialect Bean 覆盖）
    implementation(project(":backend:components:tenant-component:h2-tenant-component"))
    implementation(project(":backend:components:tenant-component:pg-tenant-component"))
    // 租户迁移：逐 SCHEMA / DATABASE 租户执行 changelog（schema 建表 + 库建表）
    implementation(project(":backend:components:tenant-component:liquibase-tenant-component"))
    implementation(project(":backend:components:security-component:jwt-auth-security-component"))
    implementation(project(":backend:components:security-component:xss-security-component"))
    implementation(project(":backend:components:security-component:captcha-auth-security-component"))
    implementation(project(":backend:components:security-component:data-permission-security-component:jpa-data-permission-security-component"))
    implementation(project(":backend:components:security-component:data-permission-security-component:cache-data-permission-security-component"))
    implementation(project(":backend:components:security-component:data-permission-security-component:server-data-permission-security-component"))
    // RBAC 服务端（鉴权）
    implementation(project(":backend:components:security-component:rbac-security-component:rbac-serve-security-component"))
    implementation(project(":backend:components:security-component:abac-security-component:core-abac-security-component"))
    implementation(project(":backend:components:security-component:abac-security-component:method-abac-security-component"))
    implementation(project(":backend:components:security-component:abac-security-component:client-abac-security-component"))
    implementation(project(":backend:components:security-component:abac-security-component:server-abac-security-component"))
    // RBAC 客户端（路由收集，可选）
    implementation(project(":backend:components:security-component:rbac-security-component:rbac-client-security-component"))
    implementation(project(":backend:components:doc-component"))
    implementation(project(":backend:components:log-component:jpa-log-component"))
    implementation(project(":backend:components:log-component:ip2region-log-component"))
    implementation(project(":backend:components:oss-component:jpa-oss-component"))
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui")
    implementation(libs.spring.boot.starter.validation)
    implementation(project(":backend:components:event-component:jdbc-event-component"))
    implementation(project(":backend:components:notification-component:jpa-notification-component"))
    implementation(project(":backend:components:notification-component:sse-notification-component"))
    implementation(project(":backend:components:notification-component:long-polling-notification-component"))
//    implementation(libs.spring.boot.starter.cache)
//    implementation(libs.spring.boot.starter.data.redis)

    implementation(libs.mapstruct)

    compileOnly(libs.lombok)
    developmentOnly(libs.spring.boot.docker.compose)
    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.spring.modulith.starter.test)
    testImplementation(libs.spring.security.test)
    testImplementation(project(":backend:components:security-component:cookie-auth-security-component"))

    annotationProcessor(libs.lombok)
    annotationProcessor(libs.spring.boot.configuration.processor)
    annotationProcessor(project(":backend:components:rest-component:rest-apt-component"))
    annotationProcessor(rootProject.libs.querydsl.apt) {
        artifact {
            classifier = "jakarta"
        }
    }
    annotationProcessor(libs.mapstruct.processor)
    // 解决 Lombok 与 MapStruct 注解处理顺序问题
    annotationProcessor(libs.lombok.mapstruct.binding)
}

// Docker 回归每次使用新容器，不能复用上一次数据库上的测试结果。
tasks.named<Test>("test") {
    if (providers.environmentVariable("SECURITY_DOCKER_TESTS").orNull == "true") {
        outputs.upToDateWhen { false }
    }
}

// Spring Data 4.1 的查询源码生成尚不能处理 Vavr Option；保留仓库契约和标准 AOT 提示。
tasks.withType<JavaExec>().configureEach {
    if (name == "processAot" || name == "processTestAot") {
        systemProperty("spring.aot.jpa.repositories.enabled", "false")
        // 远程配置客户端的目标由启动环境决定，避免 AOT 固化回环地址。
        systemProperty("config.client.server-addr", "")
    }
}
