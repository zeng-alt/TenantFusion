plugins {
    id("java-library")
    jacoco
}

dependencies {
    api(project(":backend:components:notification-component:server-notification-component"))
    compileOnly(rootProject.libs.lombok)
    annotationProcessor(rootProject.libs.lombok)
    api(project(":backend:components:tenant-component:row-tenant-component"))
    api("org.springframework.boot:spring-boot-starter-data-jpa")
    compileOnly(rootProject.libs.mapstruct)
    annotationProcessor(rootProject.libs.lombok.mapstruct.binding)
    annotationProcessor(rootProject.libs.mapstruct.processor)
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation(rootProject.libs.h2)
    testImplementation(project(":backend:components:notification-component:jdbc-notification-component"))
}
