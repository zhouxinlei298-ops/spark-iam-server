package com.github.sparkzxl.oauth.administration.shared.contract.application;

/**
 * <p>
 * 部署级受众策略读取端口（展示与契约分发共用）。
 * </p>
 *
 * <p>实现由协议面配置持有者（{@code ApolloProtocolPlaneProperties}）直接提供，
 * 映射事实（含 issuer 未配置时的 pass-through 缺省）唯一声明于该类；
 * 管理面展示与协议面契约分发都经本端口取值，不得另建第二份映射。
 * 接口放在 shared.contract 以保持 iam → administration 仅经共享契约的依赖方向。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-28
 */
public interface ProtocolPlaneAudiencePolicyReader {

    /**
     * 读取部署级受众策略的对外展示值。
     *
     * @return pass-through / default-client / required-resource；未配置部署策略时为 pass-through
     */
    String audiencePolicyValue();
}
