package org.apollo.oauth.administration.sociallogin.application.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import lombok.*;
import lombok.experimental.Accessors;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * <p>
 * 三方登录用户VO对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-28
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "ThirdLoginUserVO", description = "三方登录用户VO对象")
public class ThirdLoginUserVO implements Serializable {

    private static final long serialVersionUID = -3604619197780920151L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "租户id")
    private String tenantId;

    @ApiModelProperty("三方登录入口绑定列表")
    private List<ThirdLoginUserBindingDTO> bindings;

    @ApiModelProperty("业务用户数据")
    private String userData;

    @ApiModelProperty("业务用户ID列表：逗号分割")
    private String userIds;

    @ApiModelProperty("第三方平台标识")
    private String platform;

    @ApiModelProperty("第三方平台用户uid")
    private String uuid;

    @ApiModelProperty(value = "用户姓名")
    private String userName;

    @ApiModelProperty(value = "用户昵称")
    private String nickName;

    @ApiModelProperty("用户手机号")
    private String mobile;

    @ApiModelProperty(value = "用户性别")
    private String gender;

    @ApiModelProperty(value = "用户头像")
    private String avatar;

    @ApiModelProperty(value = "位置")
    private String location;

    @ApiModelProperty(value = "用户邮箱")
    private String email;

    @ApiModelProperty(value = "用户原始数据")
    private String additional;

    @ApiModelProperty("激活状态：0未激活，1激活")
    private Boolean activeStatus;

    @ApiModelProperty(value = "状态 0禁用,1启用")
    private Boolean status;

    @ApiModelProperty(value = "创建时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createdAt;

    @ApiModelProperty(value = "创建人id", example = "1")
    private Long createdBy;

    @ApiModelProperty(value = "更新时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updatedAt;

    @ApiModelProperty(value = "更新人id", example = "1")
    private Long updatedBy;

    /*************************额外数据*****************************/

    @ApiModelProperty("登录账号")
    private String account;

    @ApiModelProperty("属性分类：法人/自然人")
    private String userType;

    @ApiModelProperty("人员编码")
    private String employeeCode;

    @ApiModelProperty("注册证件类型：1:身份证2:普通护照,3:军官证,4:港澳居民往来内地通行证,5:台湾居民往来内地通行证,6:大陆公民来往港澳通行证,7:大陆公民来往台湾通行证,8:外国人永久居留证")
    private String idType;

    @ApiModelProperty("注册证件号码")
    private String idNum;

    @ApiModelProperty("企业名称")
    private String companyName;

    @ApiModelProperty("统一社会信用代码")
    private String creditCode;

    @ApiModelProperty("经办人")
    private String attnName;

    @ApiModelProperty("经办人手机号")
    private String attnPhone;

    @ApiModelProperty("企业法人")
    private String legalPerson;

    @ApiModelProperty("企业类型")
    private String companyType;

}
