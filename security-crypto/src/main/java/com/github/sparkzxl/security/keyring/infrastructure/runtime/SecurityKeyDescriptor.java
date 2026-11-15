package com.github.sparkzxl.security.keyring.infrastructure.runtime;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import com.github.sparkzxl.security.keyring.api.SecurityKeyAlgorithm;
import com.github.sparkzxl.security.keyring.api.SecurityKeyException;
import com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose;

/**
 * 安全键描述符。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose
 * @since 2026-10-07
 */
public final class SecurityKeyDescriptor {
    /**
     * ACTIVE 可读写，READ_ONLY 仅可读，DISABLED 禁止读写。
     *
     * @author zhouxinlei
     * @since 2026-10-07
     */
    public enum Status {
        ACTIVE,
        READ_ONLY,
        DISABLED
    }

    private final String keyId;
    private final SecurityKeyPurpose purpose;
    private final SecurityKeyAlgorithm algorithm;
    private final int writeVersion;
    private final Set<Integer> readVersions;
    private final Status status;
    private final boolean required;

    /**
     * 创建配置或基础设施对象；只在受控边界保存所需依赖。
     *
     * @param keyId        全局唯一的逻辑密钥标识
     * @param purpose      稳定密钥用途
     * @param algorithm    用途允许的算法
     * @param writeVersion 新写入的正整数版本
     * @param readVersions 允许读取的版本集合
     * @param status       密钥生命周期状态
     * @param required     启动阶段必须验证的标记
     * @param scope        固定 GLOBAL 作用域
     */
    public SecurityKeyDescriptor(
            String keyId,
            SecurityKeyPurpose purpose,
            SecurityKeyAlgorithm algorithm,
            int writeVersion,
            Collection<Integer> readVersions,
            Status status,
            boolean required,
            String scope) {
        if (keyId == null
                || !keyId.matches("[a-z0-9-]{3,64}")
                || purpose == null
                || algorithm != purpose.algorithm()
                || status == null
                || !"GLOBAL".equals(scope)
                || readVersions == null
                || writeVersion < 1
                || !readVersions.contains(writeVersion)
                || new HashSet<>(readVersions).size() != readVersions.size()) {
            throw new SecurityKeyException(SecurityKeyException.Code.INVALID_CONFIGURATION);
        }
        for (Integer version : readVersions) {
            if (version == null || version < 1) {
                throw new SecurityKeyException(SecurityKeyException.Code.INVALID_CONFIGURATION);
            }
        }
        this.keyId = keyId;
        this.purpose = purpose;
        this.algorithm = algorithm;
        this.writeVersion = writeVersion;
        this.readVersions = Collections.unmodifiableSet(new LinkedHashSet<>(readVersions));
        this.status = status;
        this.required = required;
    }

    /**
     * 返回全局唯一的逻辑密钥标识。
     *
     * @return 全局唯一的逻辑密钥标识
     */
    public String keyId() {
        return keyId;
    }

    /**
     * 返回稳定密钥用途。
     *
     * @return 稳定密钥用途
     */
    public SecurityKeyPurpose purpose() {
        return purpose;
    }

    /**
     * 返回用途允许的算法。
     *
     * @return 用途允许的算法
     */
    public SecurityKeyAlgorithm algorithm() {
        return algorithm;
    }

    /**
     * 取得当前 ACTIVE 描述符的新写入版本；无可用密钥时失败关闭。
     *
     * @return 新写入的正整数版本
     */
    public int writeVersion() {
        return writeVersion;
    }

    /**
     * 返回允许读取的版本集合。
     *
     * @return 允许读取的版本集合
     */
    public Set<Integer> readVersions() {
        return readVersions;
    }

    /**
     * 返回密钥生命周期状态。
     *
     * @return 密钥生命周期状态
     */
    public Status status() {
        return status;
    }

    /**
     * 返回启动阶段必须验证的标记。
     *
     * @return 启动阶段必须验证的标记
     */
    public boolean required() {
        return required;
    }

    /**
     * 返回固定 GLOBAL 作用域。
     *
     * @return 固定 GLOBAL 作用域
     */
    public String scope() {
        return "GLOBAL";
    }

    /**
     * 只输出允许公开的元数据，不输出材料或来源值。
     *
     * @return 仅包含元数据的对象文本
     */
    @Override
    public String toString() {
        return "SecurityKeyDescriptor["
                + keyId
                + ","
                + purpose
                + ","
                + algorithm
                + ","
                + writeVersion
                + ","
                + status
                + "]";
    }
}
