plugins { id("java-library") }

description = "授权缓存与事务提交后的失效处理"
dependencies {
    api(project(":backend:components:storage-component:api-storage-component"))
    api(rootProject.libs.vavr)
    implementation(rootProject.libs.rxjava3)
    implementation("org.springframework:spring-tx")
    implementation("org.slf4j:slf4j-api")
    implementation("tools.jackson.core:jackson-databind")
}
