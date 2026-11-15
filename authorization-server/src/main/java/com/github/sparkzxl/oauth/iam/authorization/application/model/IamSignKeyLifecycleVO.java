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
