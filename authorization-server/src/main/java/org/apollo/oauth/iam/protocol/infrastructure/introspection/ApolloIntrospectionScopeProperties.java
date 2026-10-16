package org.apollo.oauth.iam.protocol.infrastructure.introspection;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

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
     */
    private int crossClientRateLimit = 60;

    /**
     * 跨客户端自省限流窗口；缺省 1 分钟。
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
     * 获取是否启用范围化内省
     *
     * @return 启用时返回 {@code true}
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * 设置是否启用范围化内省
     *
     * @param enabled 是否启用
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * 获取受信调用方白名单
     *
     * @return 受信调用方 client id 列表；永不为 {@code null}
     */
    public List<String> getTrustedCallers() {
        return trustedCallers;
    }

    /**
     * 设置受信调用方白名单
     *
     * @param trustedCallers 受信调用方 client id 列表
     */
    public void setTrustedCallers(List<String> trustedCallers) {
        this.trustedCallers = trustedCallers == null ? new ArrayList<>() : trustedCallers;
    }

    /**
     * 获取可选 client 允许集合
     *
     * @return client id 列表；空列表表示使用「同租户」默认范围
     */
    public List<String> getClientAllowList() {
        return clientAllowList;
    }

    /**
     * 设置可选 client 允许集合
     *
     * @param clientAllowList client id 列表
     */
    public void setClientAllowList(List<String> clientAllowList) {
        this.clientAllowList = clientAllowList == null ? new ArrayList<>() : clientAllowList;
    }

    /**
     * 获取跨客户端自省限流上限
     *
     * @return 单窗口允许的最大次数
     */
    public int getCrossClientRateLimit() {
        return crossClientRateLimit;
    }

    /**
     * 设置跨客户端自省限流上限
     *
     * @param crossClientRateLimit 单窗口允许的最大次数
     */
    public void setCrossClientRateLimit(int crossClientRateLimit) {
        this.crossClientRateLimit = crossClientRateLimit;
    }

    /**
     * 获取跨客户端自省限流窗口
     *
     * @return 限流窗口
     */
    public Duration getCrossClientRateWindow() {
        return crossClientRateWindow;
    }

    /**
     * 设置跨客户端自省限流窗口
     *
     * @param crossClientRateWindow 限流窗口
     */
    public void setCrossClientRateWindow(Duration crossClientRateWindow) {
        this.crossClientRateWindow = crossClientRateWindow;
    }

    /**
     * 获取是否启用"受信调用方命中 token 受众"放行规则
     *
     * @return 启用时返回 {@code true}
     */
    public boolean isCallerAudienceMatch() {
        return callerAudienceMatch;
    }

    /**
     * 设置是否启用"受信调用方命中 token 受众"放行规则
     *
     * @param callerAudienceMatch 是否启用
     */
    public void setCallerAudienceMatch(boolean callerAudienceMatch) {
        this.callerAudienceMatch = callerAudienceMatch;
    }
}
