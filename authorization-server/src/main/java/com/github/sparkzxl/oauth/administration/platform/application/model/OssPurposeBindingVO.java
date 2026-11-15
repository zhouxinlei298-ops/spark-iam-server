package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 平台OSS用途绑定VO对象
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "OssPurposeBindingVO", description = "平台OSS用途绑定VO对象")
public class OssPurposeBindingVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    private String id;

    @ApiModelProperty("消费服务编码")
    private String serviceCode;

    @ApiModelProperty("作用域类型")
    private String scopeType;

    @ApiModelProperty("作用域标识")
    private String scopeId;

    @ApiModelProperty("OSS用途编码")
    private String purpose;

    @ApiModelProperty("固定配置ID")
    private String configId;

    @ApiModelProperty("是否启用")
    private Boolean enabled;

    @ApiModelProperty("乐观锁版本")
    private Long version;

    /**
     * 从应用命令构建管理视图。
     *
     * @param command 用途绑定命令
     * @return 用途绑定VO
     */
    public static OssPurposeBindingVO from(OssPurposeBindingCommand command) {
        return new OssPurposeBindingVO()
                .setId(String.valueOf(command.getId()))
                .setServiceCode(command.getServiceCode())
                .setScopeType(command.getScopeType())
                .setScopeId(command.getScopeId())
                .setPurpose(command.getPurpose())
                .setConfigId(String.valueOf(command.getConfigId()))
                .setEnabled(command.isEnabled())
                .setVersion(command.getVersion());
    }
}
