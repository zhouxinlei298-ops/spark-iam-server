package com.github.sparkzxl.oauth.administration.shared.domain.constant.enums;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import lombok.Getter;

/**
 * 用户类型枚举
 *
 * @author zhouxinlei
 * @since 2023-09-06 09:57:06
 */
@Getter
public enum UserTypeEnum {

    MASTER("master", "管理用户"),
    SYSTEM("system", "系统用户"),
    ENTERPRISE("enterprise", "企业用户"),
    THIRD_PARTY("third_party", "三方用户"),
    ;

    /**
     * master 租户 ID
     */
    public static final String MASTER_TENANT_ID = "master";

    /**
     * 公开注册用户默认最小角色编码
     */
    public static final String PUBLIC_REGISTRATION_ROLE_CODE = "public_registration_user";

    private final String code;
    private final String name;

    UserTypeEnum(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public static UserTypeEnum getByCode(String code) {
        UserTypeEnum[] values = values();
        for (UserTypeEnum value : values) {
            if (Objects.equals(value.code, code)) {
                return value;
            }
        }
        return null;
    }

    /**
     * 判断是否 master 租户
     *
     * @param tenantId 租户 ID
     * @return master 租户时返回 {@code true}
     */
    public static boolean isMasterTenant(String tenantId) {
        return MASTER_TENANT_ID.equals(tenantId == null ? "" : tenantId.trim());
    }

    /**
     * 读取租户允许配置的公开注册用户类型
     *
     * <p>公开注册只复用既有用户类型：master 租户可在管理用户与系统用户之间选择，其他租户
     * 只能使用系统用户。企业用户与三方用户带有组织与外部身份语义，不进入公开注册白名单。</p>
     *
     * @param tenantId 租户 ID
     * @return 按声明顺序排列的允许值
     */
    public static List<String> publicRegistrationUserTypes(String tenantId) {
        List<String> userTypes = new ArrayList<>();
        if (isMasterTenant(tenantId)) {
            userTypes.add(MASTER.code);
        }
        userTypes.add(SYSTEM.code);
        return Collections.unmodifiableList(userTypes);
    }

    /**
     * 读取租户公开注册用户类型的未配置默认值
     *
     * @param tenantId 租户 ID
     * @return 默认用户类型编码
     */
    public static String defaultPublicRegistrationUserType(String tenantId) {
        return isMasterTenant(tenantId) ? MASTER.code : SYSTEM.code;
    }

    /**
     * 判断用户类型是否为该租户允许的公开注册类型
     *
     * @param tenantId 租户 ID
     * @param code     用户类型编码
     * @return 在白名单内时返回 {@code true}
     */
    public static boolean isPublicRegistrationUserType(String tenantId, String code) {
        String normalized = code == null ? "" : code.trim();
        return publicRegistrationUserTypes(tenantId).contains(normalized);
    }

    /**
     * 解析并校验租户公开注册用户类型
     *
     * @param tenantId   租户 ID
     * @param configured 策略中配置的用户类型，空白表示未配置
     * @return 校验通过的公开注册用户类型
     * @throws IllegalArgumentException 配置值不在该租户白名单内时抛出
     */
    public static String resolvePublicRegistrationUserType(String tenantId, String configured) {
        String normalized = configured == null ? "" : configured.trim();
        if (normalized.isEmpty()) {
            return defaultPublicRegistrationUserType(tenantId);
        }
        if (!isPublicRegistrationUserType(tenantId, normalized)) {
            throw new IllegalArgumentException("公开注册用户类型无效");
        }
        return normalized;
    }
}
