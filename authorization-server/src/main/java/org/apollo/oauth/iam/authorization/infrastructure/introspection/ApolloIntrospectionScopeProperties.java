package org.apollo.oauth.iam.authorization.infrastructure.introspection;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * <p>
 * 内省范围策略配置（{@code iam.introspection.scope.*}）。
 * </p>
 *
 * <p>缺省即现状：关闭时框架默认「同 client」策略继续生效，跨客户端自省一律
 * {@code active=false}。开启后仍需调用方在受信白名单内，范围逐点放开。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-15
 */
@Data
@ConfigurationProperties(prefix = "iam.introspection.scope")
public class ApolloIntrospectionScopeProperties {

    /**
     * 是否启用范围化内省；缺省 {@code false} = 现状（同 client），可单点回滚。
     */
    private boolean enabled = false;

    /**
     * 受信调用方白名单（调用方自身的已认证 client id）；不在名单内的调用方沿用默认「同 client」。
     */
    private List<String> trustedCallers = new ArrayList<>();

    /**
     * 可选收紧项：非空时受信调用方只能自省该集合内的 client，覆盖「同租户」默认范围。
     */
    private List<String> clientAllowList = new ArrayList<>();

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
     * <p>缺省 {@code false}：跨客户端只按 allow-list 或同租户判定。开启后新增一条"caller 命中 token
     * 受众（{@code authorized_resource}）"的依据——适用于受信资源服务器自省发给自己受众的票；
     * caller 与目标资源都必须是登记数据，请求参数不参与判定。</p>
     */
    private boolean callerAudienceMatch = false;

    /**
     * 设置受信调用方白名单
     *
     * @param trustedCallers 受信调用方 client id 列表
     */
    public void setTrustedCallers(List<String> trustedCallers) {
        this.trustedCallers = trustedCallers == null ? new ArrayList<>() : trustedCallers;
    }

    /**
     * 设置可选 client 允许集合
     *
     * @param clientAllowList client id 列表
     */
    public void setClientAllowList(List<String> clientAllowList) {
        this.clientAllowList = clientAllowList == null ? new ArrayList<>() : clientAllowList;
    }

}
