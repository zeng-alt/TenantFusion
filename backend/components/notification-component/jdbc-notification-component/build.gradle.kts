plugins {
    id("java-library")
    jacoco
}

dependencies {
    api(project(":backend:components:notification-component:server-notification-component"))
    compileOnly(rootProject.libs.lombok)
    annotationProcessor(rootProject.libs.lombok)
    api("org.springframework.boot:spring-boot-starter-jdbc")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation(rootProject.libs.h2)
}
