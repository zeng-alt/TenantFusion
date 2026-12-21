plugins {
    id("java-library")
}

description = "tenant api"

dependencies {
    testImplementation("org.springframework.boot:spring-boot-starter-test")

    api(project(":backend:components:api-component"))
    api("org.springframework:spring-core")
    implementation("org.springframework.boot:spring-boot-autoconfigure")
}
