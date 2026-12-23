plugins {
    id("java-library")
    jacoco
}

dependencies {
    api(project(":backend:components:notification-component:api-notification-component"))
    compileOnly(rootProject.libs.lombok)
    annotationProcessor(rootProject.libs.lombok)
    api(project(":backend:components:feign-component"))
    api("org.springframework:spring-tx")
    api("org.springframework:spring-webmvc")
    api("org.springframework.boot:spring-boot-starter-validation")
    api(rootProject.libs.rxjava3)
    testImplementation("org.springframework.boot:spring-boot-starter-test")
}
