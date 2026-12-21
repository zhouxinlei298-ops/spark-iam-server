package com.github.sparkzxl.oauth.administration.platform.application.model;

import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssUploadTransferEnum;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/**
 * 管理变更命令，不实现toString或序列化；明文凭据仅在本次调用中消费。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Getter
@Setter
public class OssStorageChangeCommand {

    /**
     * 配置或绑定主键，新增时为空。
     */
    private Long id;

    /**
     * 全局唯一固定客户端编码。
     */
    private String clientId;

    /**
     * 管理端展示名称。
     */
    private String name;

    /**
     * 固定OSS用途编码。
     */
    private String purpose;

    /**
     * 供应商类型编码。
     */
    private String clientType;

    /**
     * 供应商服务地址。
     */
    private String endpoint;

    /**
     * 供应商区域，可为空。
     */
    private String region;

    /**
     * 访问域名，可为空。
     */
    private String domain;

    /**
     * 固定存储桶名称。
     */
    private String bucketName;

    /**
     * 对象前缀，非空时以斜杠结束。
     */
    private String objectPrefix;

    /**
     * 部署侧凭据引用，不向管理响应返回。
     */
    private String secretRef;

    /**
     * 是否允许新写，与历史读取独立。
     */
    private boolean writeEnabled;

    /**
     * 是否允许历史读取。
     */
    private boolean readEnabled;

    /**
     * 是否退役并停止新增绑定。
     */
    private boolean retired;

    /**
     * 规范化格式白名单，不含平台大小限制。
     */
    private List<String> fileFormat = new ArrayList<>();

    /**
     * 上传传输方式，取值由 OssUploadTransferEnum 固定；命令构建前 null 归一为 AUTO。
     */
    private OssUploadTransferEnum uploadTransfer;

    /**
     * 乐观锁版本，更新时提交读取版本。
     */
    private long version;

    /**
     * 本次写入的服务账号标识，不记录或回显。
     */
    private String accessKey;

    /**
     * 本次写入的服务账号密钥，不记录或回显。
     */
    private String secretKey;
}
