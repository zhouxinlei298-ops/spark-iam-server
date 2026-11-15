package com.github.sparkzxl.oauth.administration.principal.application.model;

import com.github.sparkzxl.oss.attachment.RefreshAttachmentUrls;
import com.github.sparkzxl.core.entity.UploadFileModel;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * <p>
 * 登录主体个人资料视图。
 * </p>
 *
 * <p>只保留身份自服务与 BFF 会话装配需要的资料字段，不含 RBAC（{@code rbacModel}/{@code rbacData}）、
 * 状态与状态名、职位、创建人/更新人、组织 ID 和扩展数据；这些字段属于管理面用户视图，不应随
 * {@code /bff/session} 下发到浏览器。{@code email} 与 {@code phoneNumber} 由受保护字段读投影回填掩码值，
 * 回传相同掩码时后端保留原密文。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-16
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ApiModel(value = "PersonalInfo", description = "登录主体个人资料视图对象")
@RefreshAttachmentUrls
public class PersonalInfo implements Serializable {

    private static final long serialVersionUID = -8891542711235162288L;

    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty("用户编号")
    private String userCode;

    @ApiModelProperty("租户ID")
    private String tenantId;

    @ApiModelProperty("用户类型")
    private String userType;

    @ApiModelProperty("用户类型名称")
    private String userTypeName;

    @ApiModelProperty("账号")
    private String username;

    @ApiModelProperty("用户姓名")
    private String name;

    @ApiModelProperty("昵称")
    private String nickname;

    @ApiModelProperty("性别")
    private String gender;

    @ApiModelProperty("生日")
    private String birthdate;

    @ApiModelProperty("邮箱（掩码值）")
    private String email;

    @ApiModelProperty("邮箱验证")
    private Boolean emailVerified;

    @ApiModelProperty("手机号（掩码值）")
    private String phoneNumber;

    @ApiModelProperty("手机号验证")
    private Boolean phoneNumberVerified;

    @ApiModelProperty("头像")
    private List<UploadFileModel> avatar;

    @ApiModelProperty("用户邮政编码,地址一个JSON")
    private String address;

    @ApiModelProperty("创建时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createdAt;

}
