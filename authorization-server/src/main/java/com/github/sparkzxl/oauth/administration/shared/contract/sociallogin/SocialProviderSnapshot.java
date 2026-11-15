package com.github.sparkzxl.oauth.administration.shared.contract.sociallogin;

import java.io.Serializable;

/**
 * 社交提供方快照。
 *
 * @author zhouxinlei
 * @since 2026-09-25
 */
public final class SocialProviderSnapshot implements Serializable {

    private static final long serialVersionUID = 1L;

    private final Long configurationId;
    private final String tenantId;
    private final String publicId;
    private final String configurationCode;
    private final String displayName;
    private final String icon;
    private final String entryMode;
    private final String adapterType;
    private final String adapterSource;
    private final String clientId;
    private final String clientSecretReference;
    private final String allowedScopes;
    private final String adapterSettings;
    private final String bindingPolicy;

    /**
     * SocialProviderSnapshot构造器。
     *
     * @param configurationId       配置ID
     * @param tenantId              租户ID
     * @param publicId              公开ID
     * @param configurationCode     配置编码参数
     * @param displayName           display名称参数
     * @param icon                  icon参数
     * @param entryMode             entryMode参数
     * @param adapterType           适配器类型参数
     * @param adapterSource         适配器来源参数
     * @param clientId              客户端ID
     * @param clientSecretReference 客户端密钥Reference参数
     * @param allowedScopes         允许作用域参数
     * @param adapterSettings       适配器设置参数
     * @param bindingPolicy         绑定策略参数
     */
    public SocialProviderSnapshot(Long configurationId, String tenantId, String publicId,
                                  String configurationCode, String displayName, String icon,
                                  String entryMode, String adapterType, String adapterSource,
                                  String clientId, String clientSecretReference, String allowedScopes,
                                  String adapterSettings, String bindingPolicy) {
        this.configurationId = configurationId;
        this.tenantId = tenantId;
        this.publicId = publicId;
        this.configurationCode = configurationCode;
        this.displayName = displayName;
        this.icon = icon;
        this.entryMode = entryMode;
        this.adapterType = adapterType;
        this.adapterSource = adapterSource;
        this.clientId = clientId;
        this.clientSecretReference = clientSecretReference;
        this.allowedScopes = allowedScopes;
        this.adapterSettings = adapterSettings;
        this.bindingPolicy = bindingPolicy;
    }

    /**
     * 获取配置ID。
     *
     * @return 受影响行数
     */
    public Long getConfigurationId() {
        return configurationId;
    }

    /**
     * 获取租户ID。
     *
     * @return 字符串结果
     */
    public String getTenantId() {
        return tenantId;
    }

    /**
     * 获取公开ID。
     *
     * @return 字符串结果
     */
    public String getPublicId() {
        return publicId;
    }

    /**
     * 获取配置编码。
     *
     * @return 字符串结果
     */
    public String getConfigurationCode() {
        return configurationCode;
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
     * 获取Icon。
     *
     * @return 字符串结果
     */
    public String getIcon() {
        return icon;
    }

    /**
     * 获取EntryMode。
     *
     * @return 字符串结果
     */
    public String getEntryMode() {
        return entryMode;
    }

    /**
     * 获取适配器类型。
     *
     * @return 字符串结果
     */
    public String getAdapterType() {
        return adapterType;
    }

    /**
     * 获取适配器来源。
     *
     * @return 字符串结果
     */
    public String getAdapterSource() {
        return adapterSource;
    }

    /**
     * 获取客户端ID。
     *
     * @return 字符串结果
     */
    public String getClientId() {
        return clientId;
    }

    /**
     * 获取客户端密钥Reference。
     *
     * @return 字符串结果
     */
    public String getClientSecretReference() {
        return clientSecretReference;
    }

    /**
     * 获取允许作用域。
     *
     * @return 字符串结果
     */
    public String getAllowedScopes() {
        return allowedScopes;
    }

    /**
     * 获取适配器设置。
     *
     * @return 字符串结果
     */
    public String getAdapterSettings() {
        return adapterSettings;
    }

    /**
     * 获取绑定策略。
     *
     * @return 字符串结果
     */
    public String getBindingPolicy() {
        return bindingPolicy;
    }
}
