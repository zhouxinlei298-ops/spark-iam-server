package com.github.sparkzxl.oauth.administration.shared.contract.identity;

import lombok.Getter;
import com.github.sparkzxl.oauth.sharedkernel.identity.SubjectId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;

import java.io.Serializable;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Authenticated身份快照。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Getter
public final class AuthenticatedIdentitySnapshot implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主体ID。
     */
    private final SubjectId subjectId;
    /**
     * 租户ID。
     */
    private final TenantId tenantId;
    /**
     * 用户名。
     */
    private final String username;
    /**
     * 名称
     */
    private final String name;
    /**
     * Display名称
     */
    private final String displayName;
    /**
     * 邮箱
     */
    private final String email;
    /**
     * 手机号
     */
    private final String phoneNumber;
    /**
     * Nickname
     */
    private final String nickname;
    /**
     * Avatar
     */
    private final String avatar;
    /**
     * Gender
     */
    private final String gender;
    /**
     * Birthdate
     */
    private final String birthdate;
    /**
     *  地址
     */
    private final String address;
    /**
     *  邮箱验证状态
     */
    private final Boolean emailVerified;
    /**
     *  手机号验证状态
     */
    private final Boolean phoneNumberVerified;
    /**
     *  扩展属性
     */
    private final Map<String, String> attributes;
    /**
     *  原认证读取的独立世代，不推算或查询当前世代。
     */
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

}
