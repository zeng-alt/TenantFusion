plugins {
    id("java-library")
}

description = "REST 注解 APT 处理器"

dependencies {
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation(project(":backend:components:domain-component"))
    testImplementation("org.springframework.data:spring-data-jpa")
    testImplementation(libs.mapstruct)
    testImplementation("org.assertj:assertj-core")

    api(project(":backend:components:rest-component:rest-annotation-component"))
    api(project(":backend:components:api-component"))
    api("com.squareup:javapoet:1.13.0")
    compileOnly("com.google.auto.service:auto-service-annotations:1.1.1")
    annotationProcessor("com.google.auto.service:auto-service:1.1.1")

    implementation("org.springdoc:springdoc-openapi-starter-common")
    implementation("org.springframework:spring-webmvc")
    implementation(rootProject.libs.vavr)
    implementation("org.springframework.data:spring-data-commons")
    implementation("org.springframework:spring-context")
    implementation("jakarta.servlet:jakarta.servlet-api")
}

tasks.test {
    // javac 运行在 Gradle 隔离的测试进程中，显式传递被生成代码使用的依赖。
    systemProperty("crudRest.testClasspath", classpath.asPath)
}
