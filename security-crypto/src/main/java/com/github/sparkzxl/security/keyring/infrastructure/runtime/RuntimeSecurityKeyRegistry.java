package com.github.sparkzxl.security.keyring.infrastructure.runtime;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.github.sparkzxl.security.keyring.api.SecurityKeyException;
import com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose;

/**
 * Runtime安全键注册表。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose
 * @since 2026-10-07
 */
public final class RuntimeSecurityKeyRegistry {
    private final Map<SecurityKeyPurpose, List<Entry>> entries =
            new EnumMap<>(SecurityKeyPurpose.class);
    private final Map<Entry, Map<Integer, RuntimeSecurityKey>> cache = new LinkedHashMap<>();
    private final SecurityKeyMaterialRefResolver resolver;

    /**
     * 创建配置或基础设施对象；只在受控边界保存所需依赖。
     *
     * @param properties 密钥登记与验证策略
     * @param resolver   受控材料来源解析器
     */
    public RuntimeSecurityKeyRegistry(
            SecurityKeyringProperties properties, SecurityKeyMaterialRefResolver resolver) {
        this.resolver = resolver;
        if (!properties.isFailFast() || properties.getKeys() == null) {
            fail(SecurityKeyException.Code.INVALID_CONFIGURATION);
        }
        Map<String, SecurityKeyringProperties.Key> combined =
                new LinkedHashMap<>(properties.getKeys());
        Set<String> ids = new HashSet<>();
        Map<String, String> refOwners = new HashMap<>();
        Set<SecurityKeyPurpose> active = new HashSet<>();
        for (Map.Entry<String, SecurityKeyringProperties.Key> item : combined.entrySet()) {
            SecurityKeyringProperties.Key key = item.getValue();
            if (key == null || key.getPurpose() == null) {
                fail(SecurityKeyException.Code.INVALID_CONFIGURATION);
            }
            String id = key.getKeyId() == null ? item.getKey() : key.getKeyId();
            SecurityKeyDescriptor descriptor =
                    new SecurityKeyDescriptor(
                            id,
                            key.getPurpose(),
                            key.getAlgorithm() == null
                                    ? key.getPurpose().algorithm()
                                    : key.getAlgorithm(),
                            key.getActiveVersion(),
                            key.getReadVersions(),
                            key.getStatus(),
                            key.isRequired(),
                            key.getScope());
            if (!ids.add(id)
                    || descriptor.status() == SecurityKeyDescriptor.Status.ACTIVE
                    && !active.add(descriptor.purpose())) {
                fail(SecurityKeyException.Code.DUPLICATE);
            }
            Map<Integer, String> refs = new LinkedHashMap<>(key.getVersions());
            if (key.getMaterialRef() != null) {
                if (!refs.isEmpty()) {
                    fail(SecurityKeyException.Code.INVALID_CONFIGURATION);
                }
                refs.put(descriptor.writeVersion(), key.getMaterialRef());
            }
            if (!refs.keySet().containsAll(descriptor.readVersions())) {
                fail(SecurityKeyException.Code.INVALID_CONFIGURATION);
            }
            for (Map.Entry<Integer, String> ref : refs.entrySet()) {
                if (ref.getKey() == null || ref.getKey() < 1 || ref.getValue() == null) {
                    fail(SecurityKeyException.Code.INVALID_CONFIGURATION);
                }
                String owner = refOwners.putIfAbsent(ref.getValue(), id);
                if (owner != null && !owner.equals(id)) {
                    fail(SecurityKeyException.Code.DUPLICATE);
                }
            }
            Entry entry = new Entry(descriptor, Collections.unmodifiableMap(refs));
            entries.computeIfAbsent(descriptor.purpose(), p -> new ArrayList<>()).add(entry);
            cache.put(entry, new LinkedHashMap<>());
        }
        // 一个 purpose/version 必须唯一标识一个密钥；公开读取契约不接收 keyId。
        for (List<Entry> group : entries.values()) {
            Set<Integer> readable = new HashSet<>();
            for (Entry entry : group) {
                if (entry.descriptor.status() != SecurityKeyDescriptor.Status.DISABLED) {
                    for (Integer version : entry.descriptor.readVersions()) {
                        if (!readable.add(version)) {
                            fail(SecurityKeyException.Code.DUPLICATE);
                        }
                    }
                }
            }
        }
        if (properties.isValidateOnStartup()) {
            for (Entry entry : cache.keySet()) {
                if (entry.descriptor.status() != SecurityKeyDescriptor.Status.DISABLED) {
                    for (Integer version : entry.descriptor.readVersions()) {
                        load(entry, version);
                    }
                }
            }
        }
    }

    /**
     * 仅 ACTIVE 描述符可写；缺失、非法材料或重复材料一律失败关闭。
     *
     * @param purpose 业务操作的固定密钥用途
     * @return 基础设施内部的当前写入密钥，不向业务暴露 SecretKey
     */
    public synchronized RuntimeSecurityKey requireForWrite(SecurityKeyPurpose purpose) {
        for (Entry entry : group(purpose)) {
            if (entry.descriptor.status() == SecurityKeyDescriptor.Status.ACTIVE) {
                return load(entry, entry.descriptor.writeVersion());
            }
        }
        throw new SecurityKeyException(SecurityKeyException.Code.DISABLED);
    }

    /**
     * 只读取登记版本；DISABLED 描述符和 readVersions 外版本禁止读取。
     *
     * @param purpose 解密或验证操作的固定密钥用途
     * @param version envelope 中声明的正整数版本
     * @return 基础设施内部的指定读取密钥
     */
    public synchronized RuntimeSecurityKey requireForRead(SecurityKeyPurpose purpose, int version) {
        for (Entry entry : group(purpose)) {
            if (entry.descriptor.status() != SecurityKeyDescriptor.Status.DISABLED
                    && entry.descriptor.readVersions().contains(version)) {
                return load(entry, version);
            }
        }
        throw new SecurityKeyException(SecurityKeyException.Code.DISABLED);
    }

    private List<Entry> group(SecurityKeyPurpose purpose) {
        List<Entry> group = entries.get(purpose);
        if (group == null) {
            throw new SecurityKeyException(SecurityKeyException.Code.MISSING);
        }
        return group;
    }

    private RuntimeSecurityKey load(Entry entry, int version) {
        RuntimeSecurityKey cached = cache.get(entry).get(version);
        if (cached != null) {
            return cached;
        }
        byte[] material = resolver.resolve(entry.refs.get(version));
        try {
            // 返回密钥前必须解析所有已配置的可用来源。即使另一个用途尚未消费，重复用途材料也必须被拒绝。
            for (Entry other : cache.keySet()) {
                if (!other.descriptor.keyId().equals(entry.descriptor.keyId())) {
                    for (RuntimeSecurityKey loaded : cache.get(other).values()) {
                        byte[] loadedMaterial = loaded.copyMaterial();
                        try {
                            if (MessageDigest.isEqual(material, loadedMaterial)) {
                                fail(SecurityKeyException.Code.DUPLICATE);
                            }
                        } finally {
                            Arrays.fill(loadedMaterial, (byte) 0);
                        }
                    }
                    for (String ref : other.refs.values()) {
                        byte[] otherMaterial;
                        try {
                            otherMaterial = resolver.resolve(ref);
                        } catch (SecurityKeyException e) {
                            if (e.code() == SecurityKeyException.Code.MISSING
                                    && !other.descriptor.required()) {
                                continue;
                            }
                            throw e;
                        }
                        try {
                            if (MessageDigest.isEqual(material, otherMaterial)) {
                                fail(SecurityKeyException.Code.DUPLICATE);
                            }
                        } finally {
                            Arrays.fill(otherMaterial, (byte) 0);
                        }
                    }
                }
            }
            RuntimeSecurityKey runtime =
                    new RuntimeSecurityKey(entry.descriptor, version, material);
            cache.get(entry).put(version, runtime);
            return runtime;
        } finally {
            Arrays.fill(material, (byte) 0);
        }
    }

    private static void fail(SecurityKeyException.Code code) {
        throw new SecurityKeyException(code);
    }

    /**
     * 条目。
     *
     * @author zhouxinlei
     * @since 2026-10-07
     */
    private static final class Entry {
        private final SecurityKeyDescriptor descriptor;
        private final Map<Integer, String> refs;

        private Entry(SecurityKeyDescriptor descriptor, Map<Integer, String> refs) {
            this.descriptor = descriptor;
            this.refs = refs;
        }
    }
}
