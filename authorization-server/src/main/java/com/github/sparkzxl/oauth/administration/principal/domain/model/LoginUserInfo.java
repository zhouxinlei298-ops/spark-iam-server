package com.github.sparkzxl.oauth.administration.principal.domain.model;

import com.alibaba.fastjson.JSONObject;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RBACData;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * 登录用户信息
 *
 * @author zhouxinlei
 * @since 2022-12-10 11:17:51
 */
@Data
@ApiModel(value = "LoginUserInfo", description = "登录用户信息")
public class LoginUserInfo implements Serializable {

    private static final long serialVersionUID = -7129116107018551309L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private String id;

    @ApiModelProperty(value = "用户第三方系统的唯一id")
    private String uuid;

    @ApiModelProperty("用户编号")
    private String userCode;

    @ApiModelProperty("用户类型")
    private String userType;

    @ApiModelProperty("用户类型名称")
    private String userTypeName;

    @ApiModelProperty("权限模型")
    private String rbacModel;

    @ApiModelProperty("权限模型名称")
    private String rbacModelName;

    @ApiModelProperty("账号")
    private String username;

    @ApiModelProperty("用户姓名")
    private String name;

    @ApiModelProperty("昵称")
    private String nickname;

    @ApiModelProperty("邮箱")
    private String email;

    @ApiModelProperty("邮箱验证")
    private Boolean emailVerified;

    @ApiModelProperty("生日")
    private String birthdate;

    @ApiModelProperty("性别")
    private String gender;

    @ApiModelProperty("手机号")
    private String phoneNumber;

    @ApiModelProperty("手机号验证")
    private Boolean phoneNumberVerified;

    @ApiModelProperty("用户邮政编码,地址一个JSON")
    private String address;

    @ApiModelProperty("头像")
    private String avatar;

    @ApiModelProperty("职位状态:1.在职,2.请假,3.离职")
    private Integer positionStatus;

    @ApiModelProperty("职位状态名称")
    private String positionStatusName;

    @ApiModelProperty("状态 0禁用,1启用")
    private Boolean status;

    @ApiModelProperty("状态名称")
    private String statusName;
    @ApiModelProperty("创建人id")
    private Long createdBy;
    @ApiModelProperty("创建时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createdAt;
    @ApiModelProperty("更新人id")
    private Long updatedBy;
    @ApiModelProperty("更新时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updatedAt;
    @ApiModelProperty(value = "customData", name = "扩展数据")
    private JSONObject customData;
    @ApiModelProperty("权限模型数据信息")
    private RBACData rbacData;

    /**
     * 获取状态名称。
     *
     * @return 字符串结果
     */
    public String getStatusName() {
        return this.status ? "启用" : "禁用";
    }

}
