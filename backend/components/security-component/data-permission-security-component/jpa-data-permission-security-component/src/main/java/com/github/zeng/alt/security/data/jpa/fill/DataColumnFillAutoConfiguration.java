package com.github.zeng.alt.security.data.jpa.fill;

import com.github.zeng.alt.security.data.column.DataColumnFillContext;
import com.github.zeng.alt.security.data.column.DataColumnType;
import com.github.zeng.alt.security.data.spi.DataColumnValueResolver;
import io.vavr.control.Option;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.aot.BeanFactoryInitializationAotProcessor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ImportRuntimeHints;
import org.springframework.core.io.ResourceLoader;

/**
 * 装配 DATA 列新增填充监听器和内置登录部门解析器。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@AutoConfiguration(after = HibernateJpaAutoConfiguration.class)
@ImportRuntimeHints(DataColumnFillAutoConfiguration.ListenerHints.class)
@RegisterReflectionForBinding(DataColumnInsertBindings.Reference.class)
public class DataColumnFillAutoConfiguration {
    @Bean
    static BeanFactoryInitializationAotProcessor dataColumnFillAotProcessor() {
        return new DataColumnFillAotProcessor();
    }

    @Bean
    DataColumnInsertBindings dataColumnInsertBindings(ResourceLoader resources) {
        return new DataColumnInsertBindings(resources.getClassLoader());
    }

    @Bean
    DataColumnInsertListener dataColumnInsertListener(
            DataColumnInsertBindings bindings, ObjectProvider<DataColumnValueResolver<?>> providers
    ) {
        return new DataColumnInsertListener(bindings, providers);
    }

    @Bean
    DataColumnValueResolver<Long> loginDepartmentDataColumnValueResolver() {
        return new DataColumnValueResolver<>() {
            @Override
            public String columnType() {
                return DataColumnType.DEPARTMENT;
            }

            @Override
            public Option<Long> resolve(DataColumnFillContext context) {
                return context.departmentId();
            }
        };
    }

    static final class ListenerHints implements RuntimeHintsRegistrar {
        @Override
        public void registerHints(RuntimeHints hints, ClassLoader classLoader) {
            hints.reflection().registerType(DataColumnInsertListener.class,
                    MemberCategory.INVOKE_DECLARED_CONSTRUCTORS, MemberCategory.INVOKE_DECLARED_METHODS);
        }
    }
}
