package com.github.sparkzxl.oauth.administration.shared.contract.application;

import java.io.Serializable;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * <p>
 * 租户PasskeyRP配置快照
 * </p>
 * <p>
 * 只承载已通过可信域校验的 RP 配置；租户行缺失、未启用或取值非法时不会产生快照（fail-closed）。
 * 使用无参构造与 setter 以兼容缓存序列化。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
public class PasskeyRpConfigurationSnapshot implements Serializable {

    private static final long serialVersionUID = 1L;

    private String tenantId;
    private String rpId;
    private Set<String> origins = Collections.emptySet();

    /**
     * PasskeyRpConfigurationSnapshot构造器。
     *
     */
    public PasskeyRpConfigurationSnapshot() {
    }

    /**
     * 创建 RP 配置快照
     *
     * @param tenantId 租户 ID
     * @param rpId     RP ID
     * @param origins  精确 origin 集合
     */
    public PasskeyRpConfigurationSnapshot(String tenantId, String rpId, Set<String> origins) {
        this.tenantId = tenantId;
        this.rpId = rpId;
        setOrigins(origins);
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
     * 设置租户ID。
     *
     * @param tenantId 租户ID
     */
    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    /**
     * 获取RPID。
     *
     * @return 字符串结果
     */
    public String getRpId() {
        return rpId;
    }

    /**
     * 设置RPID。
     *
     * @param rpId RPID
     */
    public void setRpId(String rpId) {
        this.rpId = rpId;
    }

    /**
     * 获取Origins。
     *
     * @return 结果列表，无匹配记录时为空
     */
    public Set<String> getOrigins() {
        return origins;
    }

    /**
     * 设置Origins。
     *
     * @param origins origins参数
     */
    public void setOrigins(Set<String> origins) {
        this.origins = Collections.unmodifiableSet(new LinkedHashSet<>(
                origins == null ? Collections.emptySet() : origins));
    }
}
