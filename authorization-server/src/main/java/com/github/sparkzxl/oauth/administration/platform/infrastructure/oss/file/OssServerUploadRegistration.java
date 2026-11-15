package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.file;

import com.github.sparkzxl.oss.entity.OssMetadata;
import java.util.Objects;
import lombok.Getter;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssUploadSession;

/**
 * 普通服务器上传的无租约登记参数，仅在持久化边界内使用。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Getter
public final class OssServerUploadRegistration {

    private final OssUploadSession session;

    private final OssUploadContentVerifier.Result verified;

    private final OssMetadata metadata;

    private final String objectName;

    /**
     * 构造当前操作持有的登记证据。
     *
     * @param session    已绑定归属和固定存储位置的上传会话
     * @param verified   实际内容验证结果
     * @param metadata   已验证对象的远端元数据
     * @param objectName 最终未签名对象键
     */
    public OssServerUploadRegistration(
            OssUploadSession session,
            OssUploadContentVerifier.Result verified,
            OssMetadata metadata,
            String objectName) {
        this.session = Objects.requireNonNull(session, "上传会话不能为空");
        this.verified = Objects.requireNonNull(verified, "验证结果不能为空");
        this.metadata = Objects.requireNonNull(metadata, "对象元数据不能为空");
        this.objectName = Objects.requireNonNull(objectName, "最终对象键不能为空");
    }
}
