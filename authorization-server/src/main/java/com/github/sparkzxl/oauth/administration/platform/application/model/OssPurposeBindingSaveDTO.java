package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 平台OSS用途绑定保存对象
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "OssPurposeBindingSaveDTO", description = "平台OSS用途绑定保存对象")
public class OssPurposeBindingSaveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID，新增时为空")
    private Long id;

    @ApiModelProperty("乐观锁版本")
    private Long version;

    @ApiModelProperty("消费服务编码")
    private String serviceCode;

    @ApiModelProperty("作用域类型")
    private String scopeType;

    @ApiModelProperty("作用域标识")
    private String scopeId;

    @ApiModelProperty("OSS用途编码")
    private String purpose;

    @ApiModelProperty("固定配置ID")
    private Long configId;

    @ApiModelProperty("是否启用")
    private Boolean enabled;

    /**
     * 转换为应用层绑定命令。
     *
     * @return 协议无关的用途绑定命令
     */
    public OssPurposeBindingCommand command() {
        OssPurposeBindingCommand command = new OssPurposeBindingCommand();
        command.setId(id);
        command.setVersion(version == null ? 0L : version);
        command.setServiceCode(serviceCode);
        command.setScopeType(scopeType);
        command.setScopeId(scopeId);
        command.setPurpose(purpose);
        command.setConfigId(configId);
        command.setEnabled(Boolean.TRUE.equals(enabled));
        return command;
    }
}
