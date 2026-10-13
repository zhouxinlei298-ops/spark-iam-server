package org.apollo.oauth.administration.sociallogin.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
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
 * 第三方登录用户绑定。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_third_login_user_binding")
@ApiModel(value = "ThirdLoginUserBinding对象", description = "三方登录入口与业务用户绑定")
public class ThirdLoginUserBinding implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("三方登录用户ID")
    @TableField("third_login_user_id")
    private Long thirdLoginUserId;

    @ApiModelProperty("三方登录入口ID")
    @TableField("callback_id")
    private String callbackId;

    @ApiModelProperty("业务用户ID")
    @TableField("user_id")
    private Long userId;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
