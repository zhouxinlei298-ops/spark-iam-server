package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.transfer;

import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStoragePolicy;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssUploadTransferEnum;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication.OssRuntimeSnapshot;

/**
 * 传输方式策略解析器：按冻结位置的发布目标选择直连/中继实现。
 *
 * <p>判定唯一入口是领域纯函数 {@link OssStoragePolicy#resolveUploadTransfer}，
 * 与上传初始化使用同一判定，避免两套策略选择不一致。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-13
 */
public final class OssTransferGateways {

    /**
     * 直连传输策略。
     */
    private final OssUploadTransferGateway direct = new DirectOssTransferGateway();

    /**
     * 中继传输策略。
     */
    private final OssUploadTransferGateway relay;

    /**
     * 创建解析器（无部署前缀形态：对外 URL 为后端相对路径）。
     */
    public OssTransferGateways() {
        this("");
    }

    /**
     * 创建解析器。
     *
     * @param browserApiPrefix 部署侧浏览器 API 前缀（如 {@code /api}），可为空
     */
    public OssTransferGateways(String browserApiPrefix) {
        this.relay = new RelayOssTransferGateway(browserApiPrefix);
    }

    /**
     * 按发布目标的传输方式解析策略。
     *
     * @param target 冻结位置的发布目标
     * @return 对应传输方式策略
     */
    public OssUploadTransferGateway resolve(OssRuntimeSnapshot.Target target) {
        return OssStoragePolicy.resolveUploadTransfer(
                        target.getUploadTransfer(), target.getEndpoint())
                        == OssUploadTransferEnum.DIRECT
                ? direct
                : relay;
    }

    /**
     * 获取中继策略（接片接口固定使用）。
     *
     * @return 中继策略
     */
    public OssUploadTransferGateway relay() {
        return relay;
    }
}
