package org.apollo.oauth.administration.protection.domain.model;

/**
 * <p>
 * 受保护字段编码常量
 * </p>
 *
 * <p>与 user-center 的 protected-fields.json 中 fieldCode 一一对应，供本服务引用避免散落的字符串字面量。
 * SDK 不维护该业务字段目录；新增字段时必须同步校验 JSON 注册。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-12 00:00:00
 */
public final class ProtectedFieldCode {

    private ProtectedFieldCode() {
    }

    // ===== 用户 =====
    /**
     * 用户手机号保护字段编码
     */
    public static final String USER_PHONE = "PHONE";
    /**
     * 用户邮箱保护字段编码
     */
    public static final String USER_EMAIL = "EMAIL";

    // ===== 社交用户 =====
    /**
     * 社交用户上游手机号。
     */
    public static final String SOCIAL_USER_MOBILE = "MOBILE";
    /**
     * 社交用户上游邮箱。
     */
    public static final String SOCIAL_USER_EMAIL = "EMAIL";

    // ===== 企业 =====
    /**
     * 企业法人证件号
     */
    public static final String ENTERPRISE_LEGAL_PERSON_ID_NUMBER = "LEGAL_PERSON_ID_NUMBER";
    /**
     * 企业法人手机号
     */
    public static final String ENTERPRISE_LEGAL_PERSON_PHONE = "LEGAL_PERSON_PHONE";
    /**
     * 企业联系人手机号
     */
    public static final String ENTERPRISE_CONTACT_PHONE = "CONTACT_PHONE";
    /**
     * 企业联系人邮箱
     */
    public static final String ENTERPRISE_CONTACT_EMAIL = "CONTACT_EMAIL";

    // ===== 企业认证 =====
    /**
     * 企业认证申请人手机号。
     */
    public static final String ENTERPRISE_AUTH_APPLY_USER_PHONE = "APPLY_USER_PHONE";

    // ===== 企业主体 =====
    /**
     * 企业基本户账号。
     */
    public static final String ENTERPRISE_SUBJECT_OPEN_BANK_ACCOUNT = "OPEN_BANK_ACCOUNT";

    // ===== ORGANIZATION 动态属性 =====
    /**
     * 组织联系电话保护字段编码；物理属性编码仍是 contactPhone。
     */
    public static final String ORGANIZATION_CONTACT_PHONE = "ORGANIZATION_CONTACT_PHONE";
    /**
     * 组织证件号保护字段编码；物理属性编码仍是 idNumber。
     *
     * <p>2026-09-23 决策：ORGANIZATION 当前生效范围为联系电话、收款账号、开户行联号
     * 三个字段；自然人证件号语义不做。该常量仅保留给历史数据迁移识别与隔离旧值，
     * 不登记新的 PolicyBinding，也不作为新增写入入口的合法保护字段。</p>
     */
    public static final String ORGANIZATION_ID_NUMBER = "ORGANIZATION_ID_NUMBER";
    /**
     * 组织收款账号保护字段编码；物理属性编码仍是 beneficiaryAccountNumber。
     */
    public static final String ORGANIZATION_BENEFICIARY_ACCOUNT_NUMBER =
            "ORGANIZATION_BENEFICIARY_ACCOUNT_NUMBER";
    /**
     * 组织开户行联号保护字段编码；物理属性编码仍是 beneficiaryOpeningBankNumber。
     */
    public static final String ORGANIZATION_BENEFICIARY_OPENING_BANK_NUMBER =
            "ORGANIZATION_BENEFICIARY_OPENING_BANK_NUMBER";
}
