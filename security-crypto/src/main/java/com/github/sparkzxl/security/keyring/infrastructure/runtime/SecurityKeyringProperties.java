package com.github.sparkzxl.security.keyring.infrastructure.runtime;

import java.util.*;
import lombok.Getter;
import lombok.Setter;
import com.github.sparkzxl.security.keyring.api.SecurityKeyAlgorithm;
import com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * SecurityKeyringProperties 的第一阶段 keyring 契约。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose
 * @since 2026-10-07
 */
@Setter
@Getter
@ConfigurationProperties(prefix = "spark.iam.security.keyring")
public class SecurityKeyringProperties {
    /**
     * 使用时始终失败关闭；默认 true，第一阶段禁止关闭。
     */
    private boolean failFast = true;

    /**
     * 启动时校验显式配置及 required 密钥；默认 false，材料通常按使用延迟加载。
     */
    private boolean validateOnStartup = false;

    /**
     * 以逻辑 keyId 为键的显式描述符集合；默认空集合，缺失用途不读取历史配置。
     */
    private Map<String, Key> keys = new LinkedHashMap<>();

    /**
     * 单个逻辑密钥的外部登记配置，只保存引用和元数据。
     *
     * @author zhouxinlei
     * @see SecurityKeyDescriptor
     * @since 2026-10-07
     */
    @Setter
    @Getter
    public static class Key {
        /**
         * 全局唯一逻辑标识；默认使用 keys map 的键，格式为 [a-z0-9-]{3,64}。
         *
         */
        private String keyId;

        /**
         * 稳定安全用途；无默认值，必须显式登记。
         */
        private SecurityKeyPurpose purpose;

        /**
         * 算法；默认由 purpose 推导，仅允许 AES_256_GCM 或 HMAC_SHA_256。
         */
        private SecurityKeyAlgorithm algorithm;

        /**
         * 新写入版本；默认 1，必须包含在 readVersions 和可用材料版本中。
         */
        private int activeVersion = 1;

        /**
         * 允许读取的正整数版本；默认 [1]，不允许重复。
         */
        private List<Integer> readVersions = new ArrayList<>(Collections.singletonList(1));

        /**
         * 生命周期状态；默认 ACTIVE，READ_ONLY 禁止写入，DISABLED 禁止读写。
         */
        private SecurityKeyDescriptor.Status status = SecurityKeyDescriptor.Status.ACTIVE;

        /**
         * 启动校验是否必须验证此用途；默认 false，使用时仍必须失败关闭。
         */
        private boolean required;

        /**
         * 密钥作用域；默认且仅允许 GLOBAL。
         */
        private String scope = "GLOBAL";

        /**
         * 单版本材料引用；默认空，只支持 env、file、property，不允许与 versions 同时使用。
         */
        private String materialRef;

        /**
         * 版本到材料引用的映射；默认空，不保存材料值。
         */
        private Map<Integer, String> versions = new LinkedHashMap<>();

        /**
         * 只输出允许公开的元数据，不输出材料或来源值。
         *
         * @return 字符串结果
         */
        @Override
        public String toString() {
            return "SecurityKeyringKey[" + keyId + "," + purpose + "]";
        }
    }
}
