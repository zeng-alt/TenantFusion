package com.github.zeng.alt.security.data.jpa.fill;

import org.springframework.aot.generate.GeneratedFiles;
import org.springframework.beans.factory.aot.BeanFactoryInitializationAotContribution;
import org.springframework.beans.factory.aot.BeanFactoryInitializationAotProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.util.ClassUtils;

import java.util.ArrayList;

/**
 * 从 JPA 管理的实体生成新增字段映射及精确的 Native 访问提示。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
final class DataColumnFillAotProcessor implements BeanFactoryInitializationAotProcessor {
    @Override
    public BeanFactoryInitializationAotContribution processAheadOfTime(ConfigurableListableBeanFactory beanFactory) {
        if (beanFactory.getParentBeanFactory() != null) {
            return null;
        }
        final var managedNames = beanFactory.getBeanProvider(PersistenceManagedTypes.class, false).orderedStream()
                .flatMap(types -> types.getManagedClassNames().stream()).distinct().sorted().toList();
        return (generation, code) -> {
            final var references = new ArrayList<DataColumnInsertBindings.Reference>();
            managedNames.forEach(name -> {
                final var entity = ClassUtils.resolveClassName(name, beanFactory.getBeanClassLoader());
                DataColumnInsertBindings.discover(entity).forEach(binding ->
                        references.add(binding.register(entity, generation.getRuntimeHints())));
            });
            generation.getGeneratedFiles().addFile(GeneratedFiles.Kind.RESOURCE, DataColumnInsertBindings.MANIFEST,
                    DataColumnInsertBindings.manifest(references));
            generation.getRuntimeHints().resources().registerPattern(DataColumnInsertBindings.MANIFEST);
        };
    }
}
