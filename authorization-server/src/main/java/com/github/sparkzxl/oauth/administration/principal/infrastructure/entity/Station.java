package com.github.sparkzxl.oauth.administration.principal.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.github.sparkzxl.mybatis.enrich.EnrichField;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.EnrichConstant;

/**
 * <p>
 * 岗位信息
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_station")
@ApiModel(value = "Station对象", description = "岗位信息")
public class Station implements Serializable {

    private static final long serialVersionUID = -6653165693515716982L;
    @ApiModelProperty(value = "主键ID", example = "1")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("类型")
    @TableField(value = "type")
    private String type;

    @ApiModelProperty("类型名称")
    @TableField(exist = false)
    @EnrichField(bindKey = "type", loader = EnrichConstant.STATION_GROUP_BEAN_NAME)
    private String typeName;

    @ApiModelProperty("编码")
    @TableField("code")
    private String code;

    @ApiModelProperty("名称")
    @TableField("name")
    private String name;

    @ApiModelProperty("状态 0禁用,1启用")
    @TableField("status")
    private Boolean status;

    @ApiModelProperty("删除状态（0：未删除，1：删除）")
    @TableField("is_delete")
    @TableLogic
    private Boolean isDelete;

    @ApiModelProperty("描述")
    @TableField("describe_")
    private String describe;

    @ApiModelProperty("创建人id")
    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private Long createdBy;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("更新人id")
    @TableField(value = "updated_by", fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;

    @ApiModelProperty("更新时间")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @ApiModelProperty("租户id")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty(value = "customData", name = "扩展数据")
    @TableField(exist = false)
    @EnrichField(bindKey = "id", loader = EnrichConstant.STATION_ATTRIBUTE_BEAN_NAME)
    private Map<String, Object> customData;

}
