plugins {
    id("java-library")
    jacoco
}

dependencies {
    api(project(":backend:components:notification-component:server-notification-component"))
    compileOnly(rootProject.libs.lombok)
    annotationProcessor(rootProject.libs.lombok)
    annotationProcessor(rootProject.libs.spring.boot.configuration.processor)
    testImplementation("org.springframework.boot:spring-boot-starter-test")
}
