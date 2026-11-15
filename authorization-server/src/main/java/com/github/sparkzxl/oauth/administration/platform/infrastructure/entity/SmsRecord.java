package com.github.sparkzxl.oauth.administration.platform.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.*;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * 短信消息记录
 *
 * @author zhouxinlei
 * @since 2024-10-09 09:57:11
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_sms_record")
@ApiModel(value = "SmsRecord对象", description = "短信消息记录")
public class SmsRecord implements Serializable {

    private static final long serialVersionUID = -7423972835521053907L;
    @ApiModelProperty(value = "主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("消息标题")
    @TableField("title")
    private String title;

    @ApiModelProperty("短信模板ID")
    @TableField("type")
    private String type;

    @ApiModelProperty("短信模板名称")
    @TableField("type_name")
    private String typeName;

    @ApiModelProperty("短信发送状态(0：待发送,1:已发送,-1:发送失败)")
    @TableField("status")
    private Integer status;

    @ApiModelProperty("消息体")
    @TableField("context")
    private String context;

    @ApiModelProperty("模板参数")
    @TableField("template_param")
    private String templateParam;

    @ApiModelProperty("接收人")
    @TableField("receiver")
    private String receiver;

    @ApiModelProperty("短信发送结果")
    @TableField("sms_result")
    private String smsResult;

    @ApiModelProperty("创建时间")
    @TableField(value = "create_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime createTime;

    @ApiModelProperty("更新时间")
    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
