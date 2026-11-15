package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 平台OSS分发目标保存对象
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "OssPublicationTargetSaveDTO", description = "平台OSS分发目标保存对象")
public class OssPublicationTargetSaveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID，新增时为空")
    private Long id;

    @ApiModelProperty("乐观锁版本")
    private Long version;

    @ApiModelProperty("目标名称")
    private String name;

    @ApiModelProperty("Nacos命名空间")
    private String namespaceId;

    @ApiModelProperty("Nacos分组")
    private String groupName;

    @ApiModelProperty("Nacos DataId")
    private String dataId;

    @ApiModelProperty("消费服务编码")
    private String serviceCode;

    @ApiModelProperty("租户范围")
    private String tenantScope;

    @ApiModelProperty("指定租户列表")
    private List<String> tenantIds = new ArrayList<>();

    @ApiModelProperty("挂载配置ID列表")
    private List<Long> configIds = new ArrayList<>();

    @ApiModelProperty("是否启用")
    private Boolean enabled;

    /**
     * 转换为应用层分发目标命令。
     *
     * @return 协议无关的分发目标命令
     */
    public OssPublicationTargetCommand command() {
        OssPublicationTargetCommand command = new OssPublicationTargetCommand();
        command.setId(id);
        command.setVersion(version == null ? 0L : version);
        command.setName(name);
        command.setNamespaceId(namespaceId);
        command.setGroupName(groupName);
        command.setDataId(dataId);
        command.setServiceCode(serviceCode);
        command.setTenantScope(tenantScope);
        command.setTenantIds(tenantIds);
        command.setConfigIds(configIds);
        command.setEnabled(Boolean.TRUE.equals(enabled));
        return command;
    }
}
