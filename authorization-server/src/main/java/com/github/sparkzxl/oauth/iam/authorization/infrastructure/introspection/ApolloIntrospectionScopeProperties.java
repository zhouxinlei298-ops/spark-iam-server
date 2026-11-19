package com.github.sparkzxl.oauth.iam.authorization.infrastructure.introspection;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * <p>
 * 内省范围策略配置（{@code spark.iam.introspection.scope.*}）。
 * </p>
 *
 * <p>缺省即现状：关闭时框架默认「同 client」策略继续生效，跨客户端自省一律
 * {@code active=false}。开启后仍需调用方登记为受信（{@code introspection_caller_trusted=1}），范围逐点放开。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-15
 */
@Data
@ConfigurationProperties(prefix = "spark.iam.introspection.scope")
public class ApolloIntrospectionScopeProperties {

    /**
     * 是否启用范围化内省；缺省 {@code false} = 现状（同 client），仅启动期装配消费，变更后须重启。
     */
    private boolean enabled = false;

    /**
     * 跨客户端自省在单个窗口内允许的最大次数；超限按 {@code active=false} 处理（fail-closed）。
     *
     */
    private int crossClientRateLimit = 60;

    /**
     * 跨客户端自省限流窗口；缺省 1 分钟。
     * -- SETTER --
     *  设置跨客户端自省限流窗口
     */
    private Duration crossClientRateWindow = Duration.ofMinutes(1);

    /**
     * 可选放行规则：受信调用方已绑定该 token 的授权资源时允许跨客户端自省。
     *
     * <p>缺省 {@code false}：跨客户端只按目标内省登记判定。开启后新增一条"caller 命中 token
     * 受众（{@code authorized_resource}）"的依据——适用于受信资源服务器自省发给自己受众的票；
     * caller 与目标资源都必须是登记数据，请求参数不参与判定。</p>
     */
    private boolean callerAudienceMatch = false;

}
