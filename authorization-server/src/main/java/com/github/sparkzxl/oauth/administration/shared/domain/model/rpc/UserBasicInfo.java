package com.github.sparkzxl.oauth.administration.shared.domain.model.rpc;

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
import org.springframework.format.annotation.DateTimeFormat;

/**
 * 用户信息响应结果
 *
 * @author zhouxinlei
 * @since 2022-12-10 11:10:40
 */
@Data
@ApiModel(value = "UserBasicInfo", description = "用户基本信息响应结果")
public class UserBasicInfo implements Serializable {

    private static final long serialVersionUID = 6098456514202162470L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private String id;

    @ApiModelProperty("用户编号")
    private String userCode;

    @ApiModelProperty("用户类型")
    private String userType;

    @ApiModelProperty("账号")
    private String username;

    @ApiModelProperty("用户姓名")
    private String name;

    @ApiModelProperty("昵称")
    private String nickname;

    @ApiModelProperty("密码")
    private String password;

    @ApiModelProperty("组织id")
    private Long organizationId;

    @ApiModelProperty("组织名称")
    private String organizationName;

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

    @ApiModelProperty("状态 0禁用,1启用")
    private Boolean status;
    @ApiModelProperty("更新时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updatedAt;
    @ApiModelProperty("租户id")
    private String tenantId;

    /**
     * 获取状态名称。
     *
     * @return 字符串结果
     */
    public String getStatusName() {
        return this.status ? "启用" : "禁用";
    }

}
