plugins { id("java-library") }

description = "数据权限服务端 SPI 和内部传输"

dependencies {
    implementation(project(":backend:components:log-component:api-log-component"))
    api(project(":backend:components:security-component:data-permission-security-component:api-data-permission-security-component"))
    implementation(project(":backend:components:feign-component"))
    implementation(project(":backend:components:security-component:api-security-component"))
    implementation(project(":backend:components:tenant-component:api-tenant-component"))
    implementation("org.springframework.boot:spring-boot-autoconfigure")
    implementation("org.springframework:spring-webmvc")
    compileOnly("jakarta.servlet:jakarta.servlet-api")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
}
