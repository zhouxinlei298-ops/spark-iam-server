package com.github.sparkzxl.oauth.bootstrap.config;

import com.github.sparkzxl.core.context.ContextTaskDecorator;
import com.github.sparkzxl.iam.core.context.propagation.IamContextContributor;
import com.github.sparkzxl.iam.core.context.propagation.MdcContextContributor;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.context.IamContextTaskDecorator;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.task.TaskDecorator;

import java.util.ArrayList;
import java.util.List;

/**
 * IAM 异步上下文传播装配（017 §10 方案 A）。
 *
 * <p>注册「sparkzxl {@code ContextTaskDecorator} → IAM {@code IamContextTaskDecorator}
 * 串联」的组合 TaskDecorator Bean 并标注 {@code @Primary}：sparkzxl
 * {@code ThreadPoolAutoConfig} 以 {@code getIfUnique()} 解析装饰器，多候选时命中
 * Primary——sparkzxl 的 OTel/MDC/Request 异步传递与 IAM 传播都保留，无需 exclude
 * sparkzxl 装配。</p>
 *
 * <p><b>开关约束</b>：IAM 总开关 {@code spark-iam.context.async-propagation.enabled}
 * 必须保持默认 false（sparkzxl 宿主禁开，否则出现竞争性 TaskDecorator Bean 使
 * sparkzxl 异步传播静默失效）；组合内的 IAM 装饰器由本类直接构造，不依赖该开关。
 * 安全上下文跨线程传递（{@code oauth-context-enabled}）默认不启用——如需开启须另行
 * 评估串身份风险，开启后其贡献者经 {@code ObjectProvider} 自动并入组合。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-02
 */
@Configuration
public class IamContextPropagationConfiguration {

    /**
     * 组合任务装饰器：先 sparkzxl 基座装饰、后 IAM 装饰（017 §10 方案 A 顺序）。
     *
     * <p>IAM 侧贡献者 = 内置 MDC 贡献者 + 宿主注册的 {@link IamContextContributor}
     * Bean（含按开关注册的安全上下文贡献者），按 order 升序稳定排序。</p>
     *
     * @param contributorProvider IAM 贡献者 Bean 提供方
     * @return 组合装饰器（Primary，多候选时被 {@code getIfUnique()} 解析）
     */
    @Bean
    @Primary
    public TaskDecorator iamSparkzxlCombinedDecorator(
            ObjectProvider<IamContextContributor> contributorProvider) {
        ContextTaskDecorator sparkzxlDecorator = new ContextTaskDecorator();
        List<IamContextContributor> contributors = new ArrayList<>();
        contributors.add(new MdcContextContributor());
        contributorProvider.orderedStream().forEach(contributors::add);
        IamContextTaskDecorator iamDecorator = new IamContextTaskDecorator(contributors);
        return runnable -> sparkzxlDecorator.decorate(iamDecorator.decorate(runnable));
    }
}
