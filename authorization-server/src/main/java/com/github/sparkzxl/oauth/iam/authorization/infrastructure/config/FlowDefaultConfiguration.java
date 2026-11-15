package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import com.github.sparkzxl.iam.flow.FlowType;
import com.github.sparkzxl.iam.flow.blueprint.DefaultFlowCompiler;
import com.github.sparkzxl.iam.flow.source.FlowDefaultsProvider;
import com.github.sparkzxl.iam.flow.task.FlowTaskRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Apollo 宿主的 Flow 默认流程配置。
 *
 * <p>仅提供 {@link FlowType#DIRECT_GRANT} 默认流程,因为它的默认图由 Apollo
 * 宿主按令牌端点直接授权形态决定。任务本身使用 spark-iam 内置的机制名:
 * 资源所有者认证由 grant handler 完成,附加验证使用 {@code verification}
 * (框架已声明支持 DIRECT_GRANT),因此 DIRECT_GRANT 不假设任何浏览器交互,
 * 交互适配由业务侧提供。其余四种 FlowType(browser / social / oauth2 / oidc)
 * 的默认流程由 spark-iam 各模块内置提供。</p>
 *
 * <p>当数据库对 DIRECT_GRANT 完全查不到定义时,引擎回退到此提供器,
 * 而非直接报错。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 14:34
 */
@Configuration
public class FlowDefaultConfiguration {

    /**
     * direct授权许可流程默认。
     *
     * @param taskRegistry 任务注册表参数
     * @return 处理结果
     */
    @Bean
    public FlowDefaultsProvider directGrantFlowDefaults(FlowTaskRegistry taskRegistry) {
        DefaultFlowCompiler compiler = new DefaultFlowCompiler(taskRegistry);
        return flowType -> flowType == FlowType.DIRECT_GRANT
                ? compiler.compile("direct-grant-default", FlowType.DIRECT_GRANT, "令牌端点直接授权流程") : null;
    }
}
