plugins {
    id("java-library")
    jacoco
}

description = "固定 schema 的 JDBC 事件存储与服务内事件管理"

dependencies {
    api(project(":backend:components:event-component:api-event-component"))
    api(project(":backend:components:feign-component"))
    api(rootProject.libs.spring.modulith.starter.jdbc)
    api(rootProject.libs.spring.modulith.starter.namastack)
    api(rootProject.libs.namastack.outbox.api)
    api(rootProject.libs.namastack.outbox.core)
    implementation("org.springframework:spring-jdbc")
    api("org.springframework.data:spring-data-commons")
    implementation("org.springframework:spring-webmvc")
    compileOnly("jakarta.servlet:jakarta.servlet-api")
    implementation("org.springframework.boot:spring-boot-liquibase")
    implementation("org.liquibase:liquibase-core")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    compileOnly(rootProject.libs.lombok)
    annotationProcessor(rootProject.libs.lombok)
    annotationProcessor(rootProject.libs.spring.boot.configuration.processor)
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.security:spring-security-test")
    testImplementation("jakarta.servlet:jakarta.servlet-api")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa")
    testRuntimeOnly(rootProject.libs.h2)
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
