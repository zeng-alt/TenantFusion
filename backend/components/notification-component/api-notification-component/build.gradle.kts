plugins {
    id("java-library")
}

dependencies {
    api(project(":backend:components:api-component"))
    implementation("org.springframework:spring-tx")
    compileOnly(rootProject.libs.lombok)
    annotationProcessor(rootProject.libs.lombok)
}
