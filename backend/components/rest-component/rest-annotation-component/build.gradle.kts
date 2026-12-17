plugins {
    id("java-library")
}

description = "REST 注解定义"

dependencies {
    api(project(":backend:components:log-component:api-log-component"))
}
