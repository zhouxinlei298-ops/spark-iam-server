package org.apollo.oauth.administration.platform.domain.model;

import lombok.Getter;
import org.apollo.protection.sdk.exception.ProtectionPreparationException;

/**
 * <p>
 * 受保护主体类型枚举
 * </p>
 *
 * <p>统一声明全部受保护聚合的主体类型编码，替代散落在注解和业务代码中的字符串字面量。
 * {@link Code} 用于保护注解，枚举实例用于扫描器、协调器和投影表的 owner_type 列；新增聚合只需在此处追加一项，
 * 仅用于 user-center 的服务端固定目录和注解常量，不属于 SDK 公共字段目录。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-12 00:00:00
 */
@Getter
public enum ProtectionOwnerType {

    /**
     * 用户聚合。
     */
    USER(Code.USER),

    /**
     * 社交用户聚合。
     */
    SOCIAL_USER(Code.SOCIAL_USER),

    /**
     * 企业聚合。
     */
    ENTERPRISE(Code.ENTERPRISE),

    /**
     * 企业认证聚合。
     */
    ENTERPRISE_AUTH(Code.ENTERPRISE_AUTH),

    /**
     * 企业基本户聚合。
     */
    ENTERPRISE_SUBJECT(Code.ENTERPRISE_SUBJECT),

    /**
     * 组织聚合，仅用于组织动态属性投影。
     */
    ORGANIZATION(Code.ORGANIZATION);

    /**
     * -- GETTER --
     * 获取投影与保护目录使用的主体类型编码。
     * <p>该编码用于运行时目录、投影和写入协调，不得由调用方依赖
     * 推导；注解参数
     * 必须使用
     * 中的编译期常量。ownerType 表示主体类别，不等同于字段的 fieldCode；
     * 本枚举不承载明文、密文或掩码。目录不匹配时调用链必须 fail-closed，并回滚当前事务或拒绝查询。</p>
     */
    private final String code;

    ProtectionOwnerType(String code) {
        this.code = code;
    }

    /**
     * 注解可用的主体类型编译期常量。
     *
     * <p>Java 注解不能调用枚举的 {@code name()} 或 {@link #getCode()}，因此将编码集中在此处。
     * ownerType 与 fieldCode 分别定位主体和保护字段，不能以业务请求值拼接或互相推导；常量只进入
     * 目录、投影和查询约束，明文、密文和掩码不得存放在常量中。错误编码会使 SDK fail-closed。</p>
      * @author zhouxinlei
      * @since 2026-10-23
     */
    public static final class Code {

        /**
         * 用户聚合主体编码。
         */
        public static final String USER = "USER";
        /**
         * 社交用户聚合主体编码。
         */
        public static final String SOCIAL_USER = "SOCIAL_USER";
        /**
         * 企业聚合主体编码。
         */
        public static final String ENTERPRISE = "ENTERPRISE";
        /**
         * 企业认证聚合主体编码。
         */
        public static final String ENTERPRISE_AUTH = "ENTERPRISE_AUTH";
        /**
         * 企业基本户聚合主体编码。
         */
        public static final String ENTERPRISE_SUBJECT = "ENTERPRISE_SUBJECT";
        /**
         * 组织聚合主体编码。
         */
        public static final String ORGANIZATION = "ORGANIZATION";

        private Code() {
        }
    }

    /**
     * 按投影表存储的编码字符串解析枚举。
     *
     * @param code 投影表 owner_type 列的值
     * @return 对应枚举，未匹配时抛出异常
     */
    public static ProtectionOwnerType fromCode(String code) {
        if (code == null) {
            throw new ProtectionPreparationException("owner type code must not be null");
        }
        for (ProtectionOwnerType type : values()) {
            if (type.getCode().equals(code)) {
                return type;
            }
        }
        throw new ProtectionPreparationException("unknown owner type: " + code);
    }
}
