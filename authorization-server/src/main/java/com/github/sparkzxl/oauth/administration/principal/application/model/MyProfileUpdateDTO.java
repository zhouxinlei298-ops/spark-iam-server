package com.github.sparkzxl.oauth.administration.principal.application.model;

import com.github.sparkzxl.core.entity.UploadFileModel;
import java.util.List;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import lombok.Data;

/**
 * 登录用户基础资料更新对象。
 *
 * <p>自服务资料字段显式白名单：不接收主键、账号、租户和邮箱/手机号等受保护身份字段。
 * 用户身份一律从登录态解析，受保护联系方式必须走独立验证流程。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
@Data
@ApiModel(value = "MyProfileUpdateDTO", description = "登录用户基础资料更新对象")
public class MyProfileUpdateDTO implements Serializable {

    private static final long serialVersionUID = -4258351384699735396L;

    @ApiModelProperty("用户姓名")
    @NotEmpty(message = "用户姓名不能为空")
    @Size(max = 64, message = "用户姓名长度不能超过64位")
    private String name;

    @ApiModelProperty("昵称")
    @NotEmpty(message = "昵称不能为空")
    @Size(max = 64, message = "昵称长度不能超过64位")
    private String nickname;

    @ApiModelProperty("性别")
    @NotEmpty(message = "性别不能为空")
    @Size(max = 16, message = "性别长度不能超过16位")
    private String gender;

    @ApiModelProperty("生日，格式 yyyy-MM-dd")
    @Pattern(regexp = "^\\d{4}-\\d{2}-\\d{2}$", message = "生日格式不正确")
    private String birthdate;

    @ApiModelProperty("用户邮政编码,地址一个JSON")
    @Size(max = 1024, message = "地址长度不能超过1024位")
    private String address;

    @ApiModelProperty("头像附件模型；持久化取首元素稳定引用，归属校验在附件签发时执行")
    private List<UploadFileModel> avatar;
}
