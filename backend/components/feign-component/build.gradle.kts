plugins {
    id("java-library")
    jacoco
}

description = "公共 Feign 服务调用：服务身份、用户委托票据与安全集成"

dependencies {
    api(rootProject.libs.vavr)
    api(rootProject.libs.rxjava3)
    api("org.springframework.boot:spring-boot-autoconfigure")
    api("org.springframework.cloud:spring-cloud-starter-openfeign")
    api(project(":backend:components:security-component:core-security-component"))
    implementation(project(":backend:components:storage-component:api-storage-component"))
    implementation("org.springframework.boot:spring-boot-http-converter")
    // classpath 已包含 Pageable，OpenFeign 的分页编码器还需要 DataWebProperties。
    runtimeOnly("org.springframework.boot:spring-boot-data-commons")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework:spring-webmvc")
    implementation("tools.jackson.core:jackson-databind")
    compileOnly(rootProject.libs.lombok)
    annotationProcessor(rootProject.libs.lombok)
    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.security:spring-security-test")
}

tasks.jacocoTestReport {
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
}

tasks.jacocoTestCoverageVerification {
    dependsOn(tasks.test)
    violationRules {
        rule {
            limit {
                counter = "LINE"
                minimum = "0.80".toBigDecimal()
            }
        }
    }
}

tasks.check { dependsOn(tasks.jacocoTestCoverageVerification) }
