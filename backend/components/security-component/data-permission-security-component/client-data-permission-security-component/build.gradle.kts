plugins { id("java-library") }

description = "数据权限客户端，通过内部用户委托读取有效范围"

dependencies {
    api(project(":backend:components:security-component:data-permission-security-component:core-data-permission-security-component"))
    implementation(project(":backend:components:feign-component"))
    implementation(project(":backend:components:security-component:api-security-component"))
    implementation(project(":backend:components:tenant-component:api-tenant-component"))
    implementation("org.springframework.boot:spring-boot-autoconfigure")
    implementation("org.springframework.boot:spring-boot-http-converter")
    implementation("org.springframework.cloud:spring-cloud-starter-openfeign")
    implementation("org.springframework.cloud:spring-cloud-starter-loadbalancer")
    implementation("org.springframework:spring-web")
    implementation("tools.jackson.core:jackson-databind")
    annotationProcessor(rootProject.libs.spring.boot.configuration.processor)
    testImplementation("org.springframework.boot:spring-boot-starter-test")
}
