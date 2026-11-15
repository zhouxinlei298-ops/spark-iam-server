package com.github.sparkzxl.oauth.protection.infrastructure.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectedEntityCatalog;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectedEntityDescriptor;
import com.github.sparkzxl.oauth.protection.infrastructure.config.DataProtectionAdapterProperties;
import com.github.sparkzxl.protection.sdk.descriptor.ProtectionDescriptor;

/**
 * 从 classpath JSON 加载保护实体目录。
 *
 * <p>支持静态字段数组文件和动态属性 {@code attributes} 对象文件，两个来源按
 * {@code entityName + fieldCode} 合并并执行重复校验。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public class ClassPathProtectionCatalogLoader {

    /** 目录 JSON 解析专用（057 迁移自 fastjson）：目录文件为自产标准 JSON，tree 导航即可 */
    private static final ObjectMapper CATALOG_MAPPER = new ObjectMapper();

    private final DataProtectionAdapterProperties properties;

    /**
     * 创建目录加载器。
     *
     * @param properties 适配配置
     */
    public ClassPathProtectionCatalogLoader(DataProtectionAdapterProperties properties) {
        this.properties = properties;
    }

    /**
     * 加载并校验保护实体目录。
     *
     * @return 不可变目录
     */
    public ProtectedEntityCatalog load() {
        Map<String, EntityAccumulator> accumulators = new LinkedHashMap<>();
        for (String location : properties.getCatalogLocations()) {
            for (JsonNode item : readItems(location)) {
                ProtectionDescriptor descriptor = descriptor(item, location);
                EntityAccumulator accumulator = accumulators.get(descriptor.getEntityName());
                if (accumulator == null) {
                    accumulator = new EntityAccumulator(descriptor.getEntityName(), descriptor.getOwnerType());
                    accumulators.put(descriptor.getEntityName(), accumulator);
                }
                accumulator.add(descriptor);
            }
        }
        List<ProtectedEntityDescriptor> descriptors = new ArrayList<>();
        for (EntityAccumulator accumulator : accumulators.values()) {
            descriptors.add(accumulator.toDescriptor());
        }
        if (descriptors.isEmpty()) {
            throw new IllegalStateException("protection catalog is empty");
        }
        return new ProtectedEntityCatalog(descriptors);
    }

    private List<JsonNode> readItems(String location) {
        String text = readResource(location);
        String trimmed = text.trim();
        List<JsonNode> items = new ArrayList<>();
        final JsonNode root;
        try {
            root = CATALOG_MAPPER.readTree(trimmed);
        } catch (IOException exception) {
            throw new IllegalStateException("protection catalog resource is not valid JSON: " + location, exception);
        }
        JsonNode array = trimmed.startsWith("[") ? root : root.get("attributes");
        if (array == null || !array.isArray()) {
            throw new IllegalStateException("protection catalog attributes are missing: " + location);
        }
        for (int index = 0; index < array.size(); index++) {
            items.add(array.get(index));
        }
        return items;
    }

    private String readResource(String location) {
        InputStream stream = Thread.currentThread().getContextClassLoader().getResourceAsStream(location);
        if (stream == null) {
            stream = getClass().getClassLoader().getResourceAsStream(location);
        }
        if (stream == null) {
            throw new IllegalStateException("protection catalog resource is missing: " + location);
        }
        StringBuilder builder = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line).append('\n');
            }
        } catch (IOException exception) {
            throw new IllegalStateException("cannot read protection catalog resource: " + location, exception);
        }
        return builder.toString();
    }

    private ProtectionDescriptor descriptor(JsonNode item, String location) {
        String entityName = required(item, "entityName", location);
        String fieldName = required(item, "fieldName", location);
        String ownerType = required(item, "ownerType", location);
        String fieldCode = required(item, "fieldCode", location);
        return new ProtectionDescriptor(entityName, fieldName, ownerType, fieldCode,
                required(item, "purpose", location), required(item, "normalizer", location),
                required(item, "maskRule", location), required(item, "indexType", location));
    }

    private String required(JsonNode item, String key, String location) {
        JsonNode value = item.get(key);
        String text = value == null ? null : value.asText();
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalStateException("protection catalog field '" + key + "' is missing in " + location);
        }
        return text.trim();
    }

    /**
     * 解析保护目录时聚合同一实体的字段，并校验归属和字段编码唯一性。
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-10-23
     */
    private static final class EntityAccumulator {

        private final String entityName;
        private final String ownerType;
        private final List<ProtectionDescriptor> descriptors = new ArrayList<>();
        private final Set<String> fieldCodes = new LinkedHashSet<>();

        private EntityAccumulator(String entityName, String ownerType) {
            this.entityName = entityName;
            this.ownerType = ownerType;
        }

        private void add(ProtectionDescriptor descriptor) {
            if (!ownerType.equals(descriptor.getOwnerType())) {
                throw new IllegalStateException("protection catalog ownerType conflict for " + entityName);
            }
            if (!fieldCodes.add(descriptor.getFieldCode())) {
                throw new IllegalStateException("duplicate protection field code: "
                        + entityName + "." + descriptor.getFieldCode());
            }
            descriptors.add(descriptor);
        }

        private ProtectedEntityDescriptor toDescriptor() {
            return new ProtectedEntityDescriptor(entityName, ownerType, descriptors);
        }
    }
}
