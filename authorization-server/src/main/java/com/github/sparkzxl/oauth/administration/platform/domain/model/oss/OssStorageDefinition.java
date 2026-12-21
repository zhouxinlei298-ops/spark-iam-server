package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

import java.util.List;
import lombok.Builder;
import lombok.Singular;
import lombok.Value;

/**
 * 不包含明文凭据的不可变存储配置，位置与clientId由领域策略保护。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Value
@Builder
public class OssStorageDefinition {

    /**
     * 配置或绑定主键，新增时为空。
     */
    private final Long id;

    /**
     * 全局唯一固定客户端编码。
     */
    private final String clientId;

    /**
     * 管理端展示名称。
     */
    private final String name;

    /**
     * 固定OSS用途编码。
     */
    private final String purpose;

    /**
     * 供应商类型编码。
     */
    private final String clientType;

    /**
     * 供应商服务地址。
     */
    private final String endpoint;

    /**
     * 供应商区域，可为空。
     */
    private final String region;

    /**
     * 访问域名，可为空。
     */
    private final String domain;

    /**
     * 固定存储桶名称。
     */
    private final String bucketName;

    /**
     * 对象前缀，非空时以斜杠结束。
     */
    private final String objectPrefix;

    /**
     * 部署侧凭据引用，不向管理响应返回。
     */
    private final String secretRef;

    /**
     * 递增配置版本，凭据轮换时刷新。
     */
    private final long revision;

    /**
     * 存储位置版本，用于历史文件定位。
     */
    private final long locationRevision;

    /**
     * 是否允许新写，与历史读取独立。
     */
    private final boolean writeEnabled;

    /**
     * 是否允许历史读取。
     */
    private final boolean readEnabled;

    /**
     * 是否退役并停止新增绑定。
     */
    private final boolean retired;

    /**
     * 乐观锁版本，更新时提交读取版本。
     */
    private final long version;

    @Singular("format")
    private final List<String> fileFormat;

    /**
     * 上传传输方式，取值由 OssUploadTransferEnum 固定，构建前 null 归一为 AUTO。
     */
    private final OssUploadTransferEnum uploadTransfer;
}
