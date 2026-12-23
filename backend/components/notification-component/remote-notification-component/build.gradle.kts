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
    implementation("org.springframework.boot:spring-boot-http-converter")
    implementation("org.springframework.boot:spring-boot-jackson")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation(rootProject.libs.h2)
    testImplementation("org.springframework:spring-jdbc")
}
