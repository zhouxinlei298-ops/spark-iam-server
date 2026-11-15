package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.management;

import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * OSS存储配置版本更新的持久化聚合参数。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Getter
@Setter
@Accessors(chain = true)
public class OssStorageConfigUpdateBO {

    /**
     * 规范化文件格式JSON白名单。
     */
    private String fileFormat;

    /**
     * 管理端展示名称。
     */
    private String name;

    /**
     * 供应商类型编码。
     */
    private String clientType;

    /**
     * 供应商服务地址。
     */
    private String endpoint;

    /**
     * 供应商区域。
     */
    private String region;

    /**
     * 访问域名。
     */
    private String domain;

    /**
     * 私有桶名称。
     */
    private String bucketName;

    /**
     * 对象键前缀。
     */
    private String objectPrefix;

    /**
     * 部署侧凭据引用。
     */
    private String secretRef;

    /**
     * 递增配置修订版本。
     */
    private Long revision;

    /**
     * 不可变位置版本。
     */
    private Long locationRevision;

    /**
     * 新写入开关。
     */
    private Integer writeEnabled;

    /**
     * 历史读取开关。
     */
    private Integer readEnabled;

    /**
     * 退役标记。
     */
    private Integer retired;

    /**
     * 保存后的乐观锁版本。
     */
    private Long version;

    /**
     * 记录更新时间。
     */
    private LocalDateTime updatedAt;

    /**
     * 可信操作主体标识。
     */
    private String actor;

    /**
     * 全局存储配置主键。
     */
    private Long configId;

    /**
     * 调用方持有的旧版本。
     */
    private Long previousVersion;
}
