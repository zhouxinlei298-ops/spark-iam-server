package com.github.sparkzxl.oauth.administration.principal.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateSerializer;
import com.github.sparkzxl.mybatis.enrich.EnrichField;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.EnrichConstant;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * <p>
 * 菜单
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_menu")
@ApiModel(value = "Menu对象", description = "菜单")
public class Menu implements Serializable {

    private static final long serialVersionUID = -4532439779772500524L;
    @ApiModelProperty(value = "主键ID", example = "1")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("菜单编码")
    @TableField(value = "code", whereStrategy = FieldStrategy.NOT_EMPTY)
    private String code;

    @ApiModelProperty("菜单标题")
    @TableField(value = "label", whereStrategy = FieldStrategy.NOT_EMPTY)
    private String label;

    @ApiModelProperty("父级菜单ID")
    @TableField(value = "parent_id", whereStrategy = FieldStrategy.NOT_NULL)
    private Long parentId;

    @ApiModelProperty("菜单类型（PC,H5）")
    @TableField(value = "type", whereStrategy = FieldStrategy.NOT_EMPTY)
    @EnrichField(ref = "typeName", loader = EnrichConstant.DICT_BEAN_NAME, dictType = "menuType")
    private String type;

    @ApiModelProperty("菜单类型名称")
    @TableField(exist = false)
    private String typeName;

    @ApiModelProperty("菜单是否可见")
    @TableField("hidden")
    private Boolean hidden;

    @ApiModelProperty("菜单图标")
    @TableField("icon")
    private String icon;

    @ApiModelProperty("菜单路径")
    @TableField("path")
    private String path;

    @ApiModelProperty("菜单位置（left:左侧，top:顶部，right:右侧，bottom:底部）")
    @TableField("position")
    @EnrichField(ref = "positionName", loader = EnrichConstant.DICT_BEAN_NAME, dictType = "positionType")
    private String position;

    @ApiModelProperty("菜单位置名称")
    @TableField(exist = false)
    private String positionName;

    @ApiModelProperty("菜单动作")
    @TableField("action")
    private String action;

    @ApiModelProperty("描述")
    @TableField("describe_")
    private String describe;

    @ApiModelProperty("排序")
    @TableField("sort")
    private Integer sort;

    @ApiModelProperty("状态 0禁用,1启用")
    @TableField("status")
    private Boolean status;

    @ApiModelProperty("删除状态（0：未删除，1：删除）")
    @TableField("is_delete")
    @TableLogic
    private Boolean isDelete;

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
    @EnrichField(bindKey = "id", loader = EnrichConstant.MENU_ATTRIBUTE_BEAN_NAME)
    private Map<String, Object> customData;

    @ApiModelProperty(value = "创建时间开始")
    @TableField(exist = false)
    @JsonDeserialize(using = LocalDateDeserializer.class)
    @JsonSerialize(using = LocalDateSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd", timezone = "GMT+8")
    private LocalDate createdAtStart;

    @ApiModelProperty(value = "创建时间结束")
    @TableField(exist = false)
    @JsonDeserialize(using = LocalDateDeserializer.class)
    @JsonSerialize(using = LocalDateSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd", timezone = "GMT+8")
    private LocalDate createdAtEnd;

}
