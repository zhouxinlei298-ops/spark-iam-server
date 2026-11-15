package com.github.sparkzxl.oauth.administration.shared.contract.identity;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 用户资料快照。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
public final class UserProfileSnapshot implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String id;
    private final String userCode;
    private final String userType;
    private final String userTypeName;
    private final String rbacModel;
    private final String rbacModelName;
    private final String username;
    private final String name;
    private final String nickname;
    private final String email;
    private final Boolean emailVerified;
    private final String birthdate;
    private final String gender;
    private final String phoneNumber;
    private final Boolean phoneNumberVerified;
    private final String address;
    private final String avatar;
    private final Boolean enabled;
    private final Long createdBy;
    private final LocalDateTime createdAt;
    private final Long updatedBy;
    private final LocalDateTime updatedAt;
    private final Map<String, Object> customData;

    /**
     * UserProfileSnapshot构造器。
     *
     * @param id                  主键ID
     * @param userCode            用户编码参数
     * @param userType            用户类型参数
     * @param userTypeName        用户类型名称参数
     * @param rbacModel           RBAC模型参数
     * @param rbacModelName       RBAC模型名称参数
     * @param username            用户名参数
     * @param name                名称参数
     * @param nickname            nickname参数
     * @param email               邮箱参数
     * @param emailVerified       邮箱Verified参数
     * @param birthdate           birthdate参数
     * @param gender              gender参数
     * @param phoneNumber         手机号编号参数
     * @param phoneNumberVerified 手机号编号Verified参数
     * @param address             地址参数
     * @param avatar              avatar参数
     * @param enabled             启用标记
     * @param createdBy           created参数
     * @param createdAt           创建时间
     * @param updatedBy           updated参数
     * @param updatedAt           更新时间
     * @param customData          custom数据参数
     */
    public UserProfileSnapshot(String id, String userCode, String userType, String userTypeName,
                               String rbacModel, String rbacModelName, String username, String name,
                               String nickname, String email, Boolean emailVerified, String birthdate,
                               String gender, String phoneNumber, Boolean phoneNumberVerified, String address,
                               String avatar, Boolean enabled, Long createdBy, LocalDateTime createdAt,
                               Long updatedBy, LocalDateTime updatedAt, Map<String, Object> customData) {
        this.id = id;
        this.userCode = userCode;
        this.userType = userType;
        this.userTypeName = userTypeName;
        this.rbacModel = rbacModel;
        this.rbacModelName = rbacModelName;
        this.username = username;
        this.name = name;
        this.nickname = nickname;
        this.email = email;
        this.emailVerified = emailVerified;
        this.birthdate = birthdate;
        this.gender = gender;
        this.phoneNumber = phoneNumber;
        this.phoneNumberVerified = phoneNumberVerified;
        this.address = address;
        this.avatar = avatar;
        this.enabled = enabled;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        this.updatedBy = updatedBy;
        this.updatedAt = updatedAt;
        this.customData = Collections.unmodifiableMap(new LinkedHashMap<>(
                customData == null ? Collections.emptyMap() : customData));
    }

    /**
     * 获取ID。
     *
     * @return 字符串结果
     */
    public String getId() {
        return id;
    }

    /**
     * 获取用户编码。
     *
     * @return 字符串结果
     */
    public String getUserCode() {
        return userCode;
    }

    /**
     * 获取用户类型。
     *
     * @return 字符串结果
     */
    public String getUserType() {
        return userType;
    }

    /**
     * 获取用户类型名称。
     *
     * @return 字符串结果
     */
    public String getUserTypeName() {
        return userTypeName;
    }

    /**
     * 获取RBAC模型。
     *
     * @return 字符串结果
     */
    public String getRbacModel() {
        return rbacModel;
    }

    /**
     * 获取RBAC模型名称。
     *
     * @return 字符串结果
     */
    public String getRbacModelName() {
        return rbacModelName;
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
     * 获取Nickname。
     *
     * @return 字符串结果
     */
    public String getNickname() {
        return nickname;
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
     * 获取邮箱Verified。
     *
     * @return 是否成功
     */
    public Boolean getEmailVerified() {
        return emailVerified;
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
     * 获取Gender。
     *
     * @return 字符串结果
     */
    public String getGender() {
        return gender;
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
     * 获取手机号编号Verified。
     *
     * @return 是否成功
     */
    public Boolean getPhoneNumberVerified() {
        return phoneNumberVerified;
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
     * 获取Avatar。
     *
     * @return 字符串结果
     */
    public String getAvatar() {
        return avatar;
    }

    /**
     * 获取启用。
     *
     * @return 是否成功
     */
    public Boolean getEnabled() {
        return enabled;
    }

    /**
     * 获取Created。
     *
     * @return 受影响行数
     */
    public Long getCreatedBy() {
        return createdBy;
    }

    /**
     * 获取Created时间。
     *
     * @return 处理结果
     */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /**
     * 获取Updated。
     *
     * @return 受影响行数
     */
    public Long getUpdatedBy() {
        return updatedBy;
    }

    /**
     * 获取Updated时间。
     *
     * @return 处理结果
     */
    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    /**
     * 获取Custom数据。
     *
     * @return 键值对结果
     */
    public Map<String, Object> getCustomData() {
        return customData;
    }
}
