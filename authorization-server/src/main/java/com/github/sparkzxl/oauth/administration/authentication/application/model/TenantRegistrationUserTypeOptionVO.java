package com.github.sparkzxl.oauth.administration.authentication.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.UserTypeEnum;

/**
 * <p>
 * 租户公开注册用户类型可选项。
 * </p>
 * <p>
 * 数据来自 {@link UserTypeEnum#publicRegistrationUserTypes(String)} 白名单，与策略保存校验共用
 * 同一判断：非 master 租户不会看到也无法保存管理用户类型，管理端不会出现「可选但保存必失败」
 * 的取值。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-17 10:00:00
 */
@Data
@NoArgsConstructor
@Accessors(chain = true)
@ApiModel(value = "TenantRegistrationUserTypeOptionVO", description = "租户公开注册用户类型可选项")
public class TenantRegistrationUserTypeOptionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "用户类型编码，如 master、system")
    private String value;

    @ApiModelProperty(value = "管理端展示名")
    private String displayName;

    @ApiModelProperty(value = "是否为该租户未配置时的默认取值")
    private boolean defaultOption;

    /**
     * 构造指定租户可选的公开注册用户类型目录
     *
     * @param tenantId 租户 ID
     * @return 按契约声明顺序排列的可选项
     */
    public static List<TenantRegistrationUserTypeOptionVO> catalog(String tenantId) {
        String defaultUserType = UserTypeEnum.defaultPublicRegistrationUserType(tenantId);
        List<TenantRegistrationUserTypeOptionVO> options = new ArrayList<>();
        for (String userType : UserTypeEnum.publicRegistrationUserTypes(tenantId)) {
            UserTypeEnum type = UserTypeEnum.getByCode(userType);
            options.add(new TenantRegistrationUserTypeOptionVO()
                    .setValue(userType)
                    .setDisplayName(type == null ? userType : type.getName())
                    .setDefaultOption(userType.equals(defaultUserType)));
        }
        return Collections.unmodifiableList(options);
    }
}
