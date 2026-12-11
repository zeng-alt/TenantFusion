plugins { id("java-library") }

description = "数据权限定义和角色规则缓存"
dependencies {
    api(project(":backend:components:security-component:data-permission-security-component:api-data-permission-security-component"))
    implementation(project(":backend:components:storage-component:api-storage-component"))
    implementation("org.springframework.boot:spring-boot-autoconfigure")
    implementation("org.springframework:spring-tx")
    implementation("org.slf4j:slf4j-api")
    implementation("tools.jackson.core:jackson-databind")
    compileOnly(rootProject.libs.lombok)
    annotationProcessor(rootProject.libs.lombok)
    annotationProcessor(rootProject.libs.spring.boot.configuration.processor)
    testImplementation("org.springframework.boot:spring-boot-starter-test")
}
