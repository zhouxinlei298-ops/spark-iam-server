package org.apollo.oauth.administration.organization.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.*;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 企业资质
 * </p>
 *
 * @author lxy
 * @since 2024-09-03
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_enterprise_qualification")
@ApiModel(value = "EnterpriseQualification对象", description = "企业资质")
public class EnterpriseQualification implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户id")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("统一社会信用代码")
    @TableField("social_credit_code")
    private String socialCreditCode;

    @ApiModelProperty("企业名称")
    @TableField("enterprise_name")
    private String enterpriseName;

    @ApiModelProperty("资质类别")
    @TableField("qualification_type")
    private String qualificationType;

    @ApiModelProperty("资质名称")
    @TableField("qualification_name")
    private String qualificationName;

    @ApiModelProperty("资质证书编号")
    @TableField("qualification_code")
    private String qualificationCode;

    @ApiModelProperty("资质截止日期")
    @TableField("qualification_end_time")
    private LocalDate qualificationEndTime;

    @ApiModelProperty("资质证书照片")
    @TableField("qualification_img")
    private String qualificationImg;

    @ApiModelProperty("删除状态（0：未删除，1：删除）")
    @TableField("is_delete")
    @TableLogic
    private Boolean isDelete;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("创建人id")
    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private Long createdBy;

    @ApiModelProperty("更新时间")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @ApiModelProperty("更新人id")
    @TableField(value = "updated_by", fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;
}
