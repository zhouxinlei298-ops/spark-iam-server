package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 平台OSS分发目标VO对象
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "OssPublicationTargetVO", description = "平台OSS分发目标VO对象")
public class OssPublicationTargetVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    private String id;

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
    private List<String> configIds = new ArrayList<>();

    @ApiModelProperty("是否启用")
    private Boolean enabled;

    /**
     * 从应用命令构建管理视图。
     *
     * @param command 分发目标命令
     * @return 分发目标VO
     */
    public static OssPublicationTargetVO from(OssPublicationTargetCommand command) {
        List<String> ids = new ArrayList<>();
        for (Long configId : command.getConfigIds()) {
            ids.add(String.valueOf(configId));
        }
        return new OssPublicationTargetVO()
                .setId(String.valueOf(command.getId()))
                .setVersion(command.getVersion())
                .setName(command.getName())
                .setNamespaceId(command.getNamespaceId())
                .setGroupName(command.getGroupName())
                .setDataId(command.getDataId())
                .setServiceCode(command.getServiceCode())
                .setTenantScope(command.getTenantScope())
                .setTenantIds(new ArrayList<>(command.getTenantIds()))
                .setConfigIds(ids)
                .setEnabled(command.isEnabled());
    }
}
