package com.github.sparkzxl.oauth.administration.platform.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * OSS配置发布目标
 *
 * @author zhouxinlei
 * @see Serializable
 * @since 2026-10-06 15:28:24
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_oss_publication_target")
@ApiModel(value = "OssPublicationTarget对象", description = "OSS配置发布目标")
public class OssPublicationTarget implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("Nacos命名空间ID（空串为public）")
    @TableField("namespace_id")
    private String namespaceId;

    @ApiModelProperty("Nacos分组名称")
    @TableField("group_name")
    private String groupName;

    @ApiModelProperty("业务侧受控配置DataId")
    @TableField("data_id")
    private String dataId;

    @ApiModelProperty("最大发布分配版本号")
    @TableField("last_allocated_version")
    private Long lastAllocatedVersion;

    @ApiModelProperty("最大回读确认版本号（0未确认）")
    @TableField("last_verified_version")
    private Long lastVerifiedVersion;

    @ApiModelProperty("回读确认快照摘要（SHA-256）")
    @TableField("last_verified_digest")
    private String lastVerifiedDigest;

    @ApiModelProperty("租约持有实例")
    @TableField(value = "lock_owner", updateStrategy = FieldStrategy.IGNORED)
    private String lockOwner;

    @ApiModelProperty("租约到期时间（UTC，毫秒）")
    @TableField(value = "locked_until", updateStrategy = FieldStrategy.IGNORED)
    private LocalDateTime lockedUntil;

    @ApiModelProperty("递增防护令牌")
    @TableField("fencing_token")
    private Long fencingToken;

    @ApiModelProperty("创建时间（UTC，毫秒）")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("创建主体标识")
    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private String createdBy;

    @ApiModelProperty("更新时间（UTC，毫秒）")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @ApiModelProperty("更新主体标识")
    @TableField(value = "updated_by", fill = FieldFill.INSERT_UPDATE)
    private String updatedBy;

    @ApiModelProperty("固定消费服务编码（旧目标待确认）")
    @TableField("service_code")
    private String serviceCode;

    @ApiModelProperty("发布目标名称（旧目标待确认）")
    @TableField("name")
    private String name;

    @ApiModelProperty("租户范围（ALL全部、SELECTED指定）")
    @TableField("tenant_scope")
    private String tenantScope;

    @ApiModelProperty("目标启用状态（0禁用、1启用）")
    @TableField("enabled")
    private Integer enabled;

    @ApiModelProperty("目标定义版本号（递增）")
    @TableField("revision")
    private Long revision;

    @ApiModelProperty("乐观锁版本号")
    @TableField("version")
    private Long version;
}
