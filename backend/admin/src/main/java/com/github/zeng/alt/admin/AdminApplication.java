package com.github.zeng.alt.admin;

import liquibase.precondition.core.SequenceExistsPrecondition;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.annotation.RegisterReflection;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
// notification.yaml 的 sequenceExists 参数由 Liquibase 在解析迁移脚本时反射写入。
@RegisterReflection(classes = SequenceExistsPrecondition.class, memberCategories = MemberCategory.INVOKE_PUBLIC_METHODS)
public class AdminApplication {

    public static void main(String[] args) {
        SpringApplication.run(AdminApplication.class, args);
    }

}
