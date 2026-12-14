package com.github.sparkzxl.oauth.administration.platform.application.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssUploadTransferEnum;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import lombok.ToString;
import lombok.experimental.Accessors;

/**
 * 平台OSS存储配置新增对象
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Data
@Accessors(chain = true)
@ToString(exclude = {"accessKey", "secretKey"})
@ApiModel(value = "OssStorageConfigSaveDTO", description = "平台OSS存储配置新增对象")
public class OssStorageConfigSaveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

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

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @ApiModelProperty(value = "服务账号标识，仅写入", access = "writeOnly")
    private String accessKey;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @ApiModelProperty(value = "服务账号密钥，仅写入", access = "writeOnly")
    private String secretKey;

    @ApiModelProperty("是否允许新写")
    private Boolean writeEnabled;

    @ApiModelProperty("是否允许历史读取")
    private Boolean readEnabled;

    @ApiModelProperty("是否退役")
    private Boolean retired;

    @ApiModelProperty("允许上传的格式白名单")
    private List<String> fileFormat = new ArrayList<>();

    @ApiModelProperty("上传传输方式（auto自动判定/relay服务端中转/direct浏览器直传）")
    private OssUploadTransferEnum uploadTransfer;

    /**
     * 转换为应用层变更命令。
     *
     * @return 协议无关的存储配置命令
     */
    public OssStorageChangeCommand command() {
        OssStorageChangeCommand command = new OssStorageChangeCommand();
        command.setName(name);
        command.setPurpose(purpose);
        command.setClientType(clientType);
        command.setEndpoint(endpoint);
        command.setRegion(region);
        command.setDomain(domain);
        command.setBucketName(bucketName);
        command.setObjectPrefix(objectPrefix);
        command.setAccessKey(accessKey);
        command.setSecretKey(secretKey);
        command.setWriteEnabled(Boolean.TRUE.equals(writeEnabled));
        command.setReadEnabled(Boolean.TRUE.equals(readEnabled));
        command.setRetired(Boolean.TRUE.equals(retired));
        command.setFileFormat(fileFormat);
        // 传输方式未显式选择时归一为 AUTO，命令与定义层取值恒为合法枚举。
        command.setUploadTransfer(
                uploadTransfer == null ? OssUploadTransferEnum.AUTO : uploadTransfer);
        return command;
    }
}
