package com.github.sparkzxl.oauth.iam.authorization.application.model;

import java.time.LocalDateTime;
import lombok.Data;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.IamSignKey;

/**
 * <p>
 * 可公开的 IAM 签名密钥元数据，不包含文件路径、摘要或 JWK 内容。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Data
public class IamSignKeyLifecycleVO {
    private Long id;
    private String issuer;
    private String keyId;
    private String keyType;
    private String algorithm;
    private String state;
    private Integer stateVersion;
    private LocalDateTime publishedAt;
    private LocalDateTime activatedAt;
    private LocalDateTime retiredAt;
    private LocalDateTime revokedAt;
    private LocalDateTime updatedAt;

    /**
     * 本节点提交后运行期刷新结果（0006 5.4：事务已提交的事实不因刷新失败改变，
     * 刷新失败时 refreshed=false 并携带稳定错误类型）。
     */
    private RuntimeRefreshVO runtimeRefresh;

    /**
     * <p>
     * 提交后本节点运行期刷新结果。
     * </p>
     */
    @Data
    public static class RuntimeRefreshVO {
        /** 本节点是否完成了运行期快照刷新。 */
        private boolean refreshed;
        /** 刷新失败的稳定错误类型；无失败时为 null。 */
        private String lastRefreshError;

        /**
         * 构建刷新成功结果。
         *
         * @return refreshed=true 的结果
         */
        public static RuntimeRefreshVO refreshed() {
            RuntimeRefreshVO vo = new RuntimeRefreshVO();
            vo.refreshed = true;
            return vo;
        }

        /**
         * 构建刷新失败结果。
         *
         * @param lastRefreshError 稳定错误类型
         * @return refreshed=false 的结果
         */
        public static RuntimeRefreshVO failed(String lastRefreshError) {
            RuntimeRefreshVO vo = new RuntimeRefreshVO();
            vo.refreshed = false;
            vo.lastRefreshError = lastRefreshError;
            return vo;
        }
    }

    /**
     * 从。
     *
     * @param source 来源参数
     * @return 结果对象
     */
    public static IamSignKeyLifecycleVO from(IamSignKey source) {
        IamSignKeyLifecycleVO target = new IamSignKeyLifecycleVO();
        target.id = source.getId();
        target.issuer = source.getIssuer();
        target.keyId = source.getKeyId();
        target.keyType = source.getKeyType();
        target.algorithm = source.getAlgorithm();
        target.state = source.getState();
        target.stateVersion = source.getStateVersion();
        target.publishedAt = source.getPublishedAt();
        target.activatedAt = source.getActivatedAt();
        target.retiredAt = source.getRetiredAt();
        target.revokedAt = source.getRevokedAt();
        target.updatedAt = source.getUpdatedAt();
        return target;
    }
}