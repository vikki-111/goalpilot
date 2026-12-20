package com.goalpilot.config;

import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.context.annotation.Configuration;

/**
 * Forces the JPA EntityManagerFactory bean definition to depend on "flyway", so Flyway
 * migrates before Hibernate validates the schema. This is the only reliable way to
 * order the two without relying on auto-configuration internals.
 */
@Configuration
public class JpaOrderingConfig implements BeanDefinitionRegistryPostProcessor {

    @Override
    public void postProcessBeanDefinitionRegistry(BeanDefinitionRegistry registry) throws BeansException {
        if (!registry.containsBeanDefinition("entityManagerFactory")) {
            return;
        }
        BeanDefinition emf = registry.getBeanDefinition("entityManagerFactory");
        String[] existing = emf.getDependsOn();
        emf.setDependsOn(existing == null ? new String[]{"flyway"} : append(existing, "flyway"));
    }

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) {
        // no-op
    }

    private static String[] append(String[] values, String value) {
        String[] out = new String[values.length + 1];
        System.arraycopy(values, 0, out, 0, values.length);
        out[values.length] = value;
        return out;
    }
}
