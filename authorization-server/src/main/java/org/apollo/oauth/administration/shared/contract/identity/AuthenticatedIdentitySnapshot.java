package org.apollo.oauth.administration.shared.contract.identity;

import java.io.Serializable;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.apollo.oauth.sharedkernel.identity.SubjectId;
import org.apollo.oauth.sharedkernel.identity.TenantId;

/**
 * Authenticated身份快照。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
public final class AuthenticatedIdentitySnapshot implements Serializable {

    private static final long serialVersionUID = 1L;

    private final SubjectId subjectId;
    private final TenantId tenantId;
    private final String username;
    private final String name;
    private final String displayName;
    private final String email;
    private final String phoneNumber;
    private final String nickname;
    private final String avatar;
    private final String gender;
    private final String birthdate;
    private final String address;
    private final Boolean emailVerified;
    private final Boolean phoneNumberVerified;
    private final Map<String, String> attributes;
    /** 原认证读取的独立世代；缺失表示旧快照，不允许读取当前值补齐。 */
    private final Long credentialGeneration;

    /**
     * AuthenticatedIdentitySnapshot构造器。
     *
     * @param subjectId           主体ID
     * @param tenantId            租户ID
     * @param username            用户名参数
     * @param name                名称参数
     * @param displayName         display名称参数
     * @param email               邮箱参数
     * @param phoneNumber         手机号编号参数
     * @param nickname            nickname参数
     * @param avatar              avatar参数
     * @param gender              gender参数
     * @param birthdate           birthdate参数
     * @param address             地址参数
     * @param emailVerified       邮箱Verified参数
     * @param phoneNumberVerified 手机号编号Verified参数
     * @param attributes          属性参数
     */
    public AuthenticatedIdentitySnapshot(SubjectId subjectId, TenantId tenantId, String username, String name,
                                         String displayName, String email, String phoneNumber, String nickname,
                                         String avatar, String gender, String birthdate, String address,
                                         Boolean emailVerified, Boolean phoneNumberVerified,
                                         Map<String, String> attributes) {
        this(subjectId, tenantId, username, name, displayName, email, phoneNumber, nickname, avatar,
                gender, birthdate, address, emailVerified, phoneNumberVerified, attributes, null);
    }

    /**
     * 从原始可信用户读取构造带独立凭据世代的不可变快照，不从扩展属性取世代。
     *
     * @param subjectId 主体标识
     * @param tenantId 租户标识
     * @param username 登录账号
     * @param name 名称
     * @param displayName 显示名称
     * @param email 受保护邮箱投影
     * @param phoneNumber 受保护手机号投影
     * @param nickname 昵称
     * @param avatar 头像
     * @param gender 性别
     * @param birthdate 出生日期
     * @param address 地址
     * @param emailVerified 邮箱验证状态
     * @param phoneNumberVerified 手机验证状态
     * @param attributes 扩展资料，不作为凭据世代来源
     * @param credentialGeneration 原认证读取的独立正数世代，旧快照可为空
     */
    public AuthenticatedIdentitySnapshot(SubjectId subjectId, TenantId tenantId, String username, String name,
                                         String displayName, String email, String phoneNumber, String nickname,
                                         String avatar, String gender, String birthdate, String address,
                                         Boolean emailVerified, Boolean phoneNumberVerified,
                                         Map<String, String> attributes, Long credentialGeneration) {
        if (credentialGeneration != null && credentialGeneration <= 0) {
            throw new IllegalArgumentException("credential generation must be positive");
        }
        this.credentialGeneration = credentialGeneration;
        if (subjectId == null || tenantId == null) {
            throw new IllegalArgumentException("subjectId and tenantId are required");
        }
        this.subjectId = subjectId;
        this.tenantId = tenantId;
        this.username = username;
        this.name = name;
        this.displayName = displayName;
        this.email = email;
        this.phoneNumber = phoneNumber;
        this.nickname = nickname;
        this.avatar = avatar;
        this.gender = gender;
        this.birthdate = birthdate;
        this.address = address;
        this.emailVerified = emailVerified;
        this.phoneNumberVerified = phoneNumberVerified;
        this.attributes = Collections.unmodifiableMap(new LinkedHashMap<>(
                attributes == null ? Collections.emptyMap() : attributes));
    }

    /**
     * 获取原认证读取的独立世代，不推算或查询当前世代。
     *
     * @return 原认证世代，旧快照缺失时为空
     */
    public Long getCredentialGeneration() {
        return credentialGeneration;
    }

    /**
     * 获取主体ID。
     *
     * @return 处理结果
     */
    public SubjectId getSubjectId() {
        return subjectId;
    }

    /**
     * 获取租户ID。
     *
     * @return 处理结果
     */
    public TenantId getTenantId() {
        return tenantId;
    }

    /**
     * 获取用户名。
     *
     * @return 字符串结果
     */
    public String getUsername() {
        return username;
    }

    /**
     * 获取名称。
     *
     * @return 字符串结果
     */
    public String getName() {
        return name;
    }

    /**
     * 获取Display名称。
     *
     * @return 字符串结果
     */
    public String getDisplayName() {
        return displayName;
    }

    /**
     * 获取邮箱。
     *
     * @return 字符串结果
     */
    public String getEmail() {
        return email;
    }

    /**
     * 获取手机号编号。
     *
     * @return 字符串结果
     */
    public String getPhoneNumber() {
        return phoneNumber;
    }

    /**
     * 获取Nickname。
     *
     * @return 字符串结果
     */
    public String getNickname() {
        return nickname;
    }

    /**
     * 获取Avatar。
     *
     * @return 字符串结果
     */
    public String getAvatar() {
        return avatar;
    }

    /**
     * 获取Gender。
     *
     * @return 字符串结果
     */
    public String getGender() {
        return gender;
    }

    /**
     * 获取Birthdate。
     *
     * @return 字符串结果
     */
    public String getBirthdate() {
        return birthdate;
    }

    /**
     * 获取地址。
     *
     * @return 字符串结果
     */
    public String getAddress() {
        return address;
    }

    /**
     * 获取邮箱Verified。
     *
     * @return 是否成功
     */
    public Boolean getEmailVerified() {
        return emailVerified;
    }

    /**
     * 获取手机号编号Verified。
     *
     * @return 是否成功
     */
    public Boolean getPhoneNumberVerified() {
        return phoneNumberVerified;
    }

    /**
     * 获取属性。
     *
     * @return 键值对结果
     */
    public Map<String, String> getAttributes() {
        return attributes;
    }
}
