plugins { id("java-library") }

description = "数据权限契约和范围模型"
dependencies {
    api(rootProject.libs.vavr)
    api("jakarta.validation:jakarta.validation-api")
}
