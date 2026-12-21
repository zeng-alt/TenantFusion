plugins {
    id("java-library")
}

description = "缓存api"

dependencies {
    testImplementation("org.springframework.boot:spring-boot-starter-test")

    implementation(project(":backend:components:api-component"))
    implementation("org.springframework.boot:spring-boot-autoconfigure")
}
