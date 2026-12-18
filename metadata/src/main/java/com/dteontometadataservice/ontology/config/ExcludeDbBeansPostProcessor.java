package com.dteontometadataservice.ontology.config;

import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.stereotype.Component;
import java.util.Arrays;
import java.util.List;

@Component
public class ExcludeDbBeansPostProcessor implements BeanDefinitionRegistryPostProcessor {
    private static final List<String> DB_BEAN_NAMES = Arrays.asList(
        "vendorProperties", "databaseIdProvider", "dataSource", "sqlSessionFactoryBean",
        "transactionManager", "sqlSessionTemplate", "sqlSessionTemplateBatch",
        "mapperManager", "mapperFilesMgr", "myBatisMapperInit", "mapperScannerConfigurer"
    );

    @Override
    public void postProcessBeanDefinitionRegistry(BeanDefinitionRegistry registry) throws BeansException {
        for (String beanName : DB_BEAN_NAMES) {
            if (registry.containsBeanDefinition(beanName)) {
                registry.removeBeanDefinition(beanName);
            }
        }
    }

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
        // no-op
    }
}
