package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageDefinition;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssUploadTransferEnum;

/**
 * 平台OSS存储配置VO对象
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "OssStorageConfigVO", description = "平台OSS存储配置VO对象")
public class OssStorageConfigVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    private String id;

    @ApiModelProperty("固定客户端编码")
    private String clientId;

    @ApiModelProperty("配置名称")
    private String name;

    @ApiModelProperty("OSS用途编码")
    private String purpose;

    @ApiModelProperty("供应商类型编码")
    private String clientType;

    @ApiModelProperty("供应商服务地址")
    private String endpoint;

    @ApiModelProperty("供应商区域")
    private String region;

    @ApiModelProperty("自定义访问域名")
    private String domain;

    @ApiModelProperty("固定存储桶名称")
    private String bucketName;

    @ApiModelProperty("对象前缀")
    private String objectPrefix;

    @ApiModelProperty("配置版本")
    private Long revision;

    @ApiModelProperty("位置版本")
    private Long locationRevision;

    @ApiModelProperty("乐观锁版本")
    private Long version;

    @ApiModelProperty("是否允许新写")
    private Boolean writeEnabled;

    @ApiModelProperty("是否允许历史读取")
    private Boolean readEnabled;

    @ApiModelProperty("是否退役")
    private Boolean retired;

    @ApiModelProperty("格式白名单")
    private List<String> fileFormat = new ArrayList<>();

    @ApiModelProperty("上传传输方式（auto自动判定/relay服务端中转/direct浏览器直传）")
    private OssUploadTransferEnum uploadTransfer;

    @ApiModelProperty("是否已配置凭据")
    private Boolean credentialsConfigured;

    /**
     * 从领域定义构建脱敏管理视图。
     *
     * @param definition 领域存储配置定义
     * @return 不含凭据引用的管理VO
     */
    public static OssStorageConfigVO from(OssStorageDefinition definition) {
        return new OssStorageConfigVO()
                .setId(String.valueOf(definition.getId()))
                .setClientId(definition.getClientId())
                .setName(definition.getName())
                .setPurpose(definition.getPurpose())
                .setClientType(definition.getClientType())
                .setEndpoint(definition.getEndpoint())
                .setRegion(definition.getRegion())
                .setDomain(definition.getDomain())
                .setBucketName(definition.getBucketName())
                .setObjectPrefix(definition.getObjectPrefix())
                .setRevision(definition.getRevision())
                .setLocationRevision(definition.getLocationRevision())
                .setVersion(definition.getVersion())
                .setWriteEnabled(definition.isWriteEnabled())
                .setReadEnabled(definition.isReadEnabled())
                .setRetired(definition.isRetired())
                .setFileFormat(new ArrayList<>(definition.getFileFormat()))
                .setUploadTransfer(definition.getUploadTransfer())
                .setCredentialsConfigured(definition.getSecretRef() != null);
    }
}
