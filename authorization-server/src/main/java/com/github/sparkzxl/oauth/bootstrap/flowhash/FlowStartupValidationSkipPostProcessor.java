package com.github.sparkzxl.oauth.bootstrap.flowhash;

import com.github.sparkzxl.iam.flow.binding.VersionedFlowLoader;
import com.github.sparkzxl.iam.flow.source.FlowDefinitionLoader;
import com.github.sparkzxl.iam.flow.support.FlowInfrastructureFactory;
import com.github.sparkzxl.iam.flow.task.FlowTaskRegistry;
import com.github.sparkzxl.iam.flow.validation.FlowConfigurationValidator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.BeanFactoryAware;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 一次性摘要重算期间跳过 Flow 启动期校验。
 * </p>
 *
 * <p>SparkIAM 的 {@code flowConfigurationValidator} 在 Bean 创建阶段解析默认 Flow，摘要不匹配即终止启动；
 * 离线重算工具恰恰必须在「摘要尚未收敛」的状态下启动，因此这里把该 Bean 的定义替换为
 * <b>不调用 {@code validateAll()}</b> 的等价实例，供 {@code flowDefaultResolver} 等上游 Bean 正常注入。</p>
 *
 * <p>仅在 {@code apollo.flow.content-hash.tool} 存在时生效（{@link ConditionalOnProperty}）；
 * 正常运行路径不注册本 Bean，生产语义不变。工具进程完成重算后立即退出，
 * 随后必须以正常启动方式重新校验（下一次启动会真正执行 {@code validateAll()}）。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-19
 */
@Slf4j
@Component
@ConditionalOnProperty(name = FlowContentHashTool.TOOL_PROPERTY)
public class FlowStartupValidationSkipPostProcessor
        implements BeanDefinitionRegistryPostProcessor, BeanFactoryAware {

    private static final String VALIDATOR_BEAN_NAME = "flowConfigurationValidator";

    private BeanFactory beanFactory;

    /**
     * {@inheritDoc}
     */
    @Override
    public void setBeanFactory(BeanFactory beanFactory) throws BeansException {
        this.beanFactory = beanFactory;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void postProcessBeanDefinitionRegistry(BeanDefinitionRegistry registry) {
        if (!registry.containsBeanDefinition(VALIDATOR_BEAN_NAME)) {
            return;
        }
        BeanDefinition replaced = registry.getBeanDefinition(VALIDATOR_BEAN_NAME);
        registry.removeBeanDefinition(VALIDATOR_BEAN_NAME);
        registry.registerBeanDefinition(VALIDATOR_BEAN_NAME,
                new RootBeanDefinition(FlowConfigurationValidator.class, this::createValidatorWithoutValidation));
        log.warn("Flow startup validation skipped for the one-off content hash recalculation tool: "
                        + "bean={}, previousFactoryBean={}",
                VALIDATOR_BEAN_NAME, replaced.getFactoryMethodName());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) {
        // 无需修改 Bean 实例，仅替换定义。
    }

    private FlowConfigurationValidator createValidatorWithoutValidation() {
        FlowDefinitionLoader loader = beanFactory.getBean(FlowDefinitionLoader.class);
        FlowTaskRegistry registry = beanFactory.getBean(FlowTaskRegistry.class);
        VersionedFlowLoader versionedLoader = beanFactory.getBeanProvider(VersionedFlowLoader.class).getIfAvailable();
        return FlowInfrastructureFactory.configurationValidator(loader, versionedLoader, registry);
    }
}
