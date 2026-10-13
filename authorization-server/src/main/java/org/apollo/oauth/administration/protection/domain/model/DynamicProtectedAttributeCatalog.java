package org.apollo.oauth.administration.protection.domain.model;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.protection.domain.model.ProtectionOwnerType;
import org.apollo.protection.sdk.descriptor.ProtectedFieldDescriptorLoader;
import org.apollo.protection.sdk.descriptor.ProtectionDescriptor;
import org.apollo.protection.sdk.descriptor.config.JsonProtectionDescriptorLoader;

/**
 * spark-iam-server 私有的动态受保护属性目录。
 *
 * <p>目录在 Bean 构造时读取代码内 JSON、构建不可变索引并完成静态目录校验。租户模板字段
 * 属于可选业务配置：受保护物理字段存在即纳入保护，缺失时不影响进程启动。类本身实现 SDK 的
 * {@link ProtectedFieldDescriptorLoader}，但 {@link #load()} 只返回通用
 * {@link ProtectionDescriptor}；模板编码、物理字段编码和模板字段存在性校验全部留在本服务内。
 * 目录缺失、字段重复、模板映射缺失或配置拼写错误都会导致启动失败，不允许明文降级。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public class DynamicProtectedAttributeCatalog implements ProtectedFieldDescriptorLoader {

    static final String RESOURCE = "protection/dynamic-protected-attributes.json";
    private static final Set<String> ROOT_FIELDS = unmodifiableSet("catalogVersion", "attributes");
    private static final Set<String> ATTRIBUTE_FIELDS = unmodifiableSet("templateCode", "ownerType",
            "physicalFieldCode", "entityName", "fieldName", "fieldCode", "purpose", "normalizer",
            "maskRule", "indexType");

    private final List<DynamicProtectedAttributeMapping> mappings;
    private final Map<String, DynamicProtectedAttributeMapping> byPhysicalCode;
    private final Map<String, DynamicProtectedAttributeMapping> byProtectionCode;

    private DynamicProtectedAttributeCatalog(JSONObject configuration, JsonProtectionDescriptorLoader staticLoader) {
        if (configuration == null) {
            throw new DynamicProtectedAttributeCatalogException("dynamic protected attribute catalog is required");
        }
        validateRoot(configuration);
        int catalogVersion = configuration.getIntValue("catalogVersion");
        if (catalogVersion < 1) {
            throw new DynamicProtectedAttributeCatalogException("dynamic attribute catalog version must be positive");
        }
        JSONArray attributes = configuration.getJSONArray("attributes");
        if (attributes == null || attributes.isEmpty()) {
            throw new DynamicProtectedAttributeCatalogException("dynamic protected attributes are required");
        }

        List<DynamicProtectedAttributeMapping> parsed = new ArrayList<>();
        Map<String, DynamicProtectedAttributeMapping> physicalIndex = new LinkedHashMap<>();
        Map<String, DynamicProtectedAttributeMapping> protectionIndex = new LinkedHashMap<>();
        Set<String> descriptorIdentities = new HashSet<>();
        for (int index = 0; index < attributes.size(); index++) {
            DynamicProtectedAttributeMapping mapping = parse(attributes.getJSONObject(index), index);
            String physicalKey = key(mapping.getOwnerType(), mapping.getPhysicalFieldCode());
            String protectionKey = key(mapping.getOwnerType(), mapping.getFieldCode());
            String identity = mapping.getEntityName() + ':' + mapping.getFieldName() + ':' + mapping.getPurpose();
            if (physicalIndex.put(physicalKey, mapping) != null) {
                throw new DynamicProtectedAttributeCatalogException("duplicate dynamic physical field code");
            }
            if (protectionIndex.put(protectionKey, mapping) != null) {
                throw new DynamicProtectedAttributeCatalogException("duplicate dynamic protection field code");
            }
            if (!descriptorIdentities.add(identity)) {
                throw new DynamicProtectedAttributeCatalogException("duplicate dynamic policy binding identity");
            }
            parsed.add(mapping);
        }
        validateSupportedMappings(parsed);
        validateStaticOverlap(protectionIndex, staticLoader);
        this.mappings = Collections.unmodifiableList(parsed);
        this.byPhysicalCode = Collections.unmodifiableMap(physicalIndex);
        this.byProtectionCode = Collections.unmodifiableMap(protectionIndex);
    }

    /**
     * 从固定 classpath 目录创建生产对象，资源缺失或校验失败会中止装配。
     *
     * @param staticLoader staticLoader参数
     * @return 处理结果
     */
    public static DynamicProtectedAttributeCatalog fromResource(JsonProtectionDescriptorLoader staticLoader) {
        return fromResource(RESOURCE, staticLoader);
    }

    /**
     * 从指定 classpath 资源创建对象，用于覆盖启动期资源读取和解析失败。
     *
     * @param resource     资源参数
     * @param staticLoader staticLoader参数
     * @return 处理结果
     */
    public static DynamicProtectedAttributeCatalog fromResource(String resource,
                                                                JsonProtectionDescriptorLoader staticLoader) {
        return fromConfiguration(readJson(resource), staticLoader);
    }

    /**
     * 从已解析的目录配置创建对象，供启动校验测试复用同一构造路径。
     */
    static DynamicProtectedAttributeCatalog fromConfiguration(JSONObject configuration,
                                                              JsonProtectionDescriptorLoader staticLoader) {
        return new DynamicProtectedAttributeCatalog(configuration, staticLoader);
    }

    /**
     * 向 SDK 只暴露通用 descriptor；返回集合不包含物理编码、模板编码或存储定位。
     *
     * @return 结果列表，无匹配记录时为空
     */
    @Override
    public Collection<ProtectionDescriptor> load() {
        List<ProtectionDescriptor> descriptors = new ArrayList<>(mappings.size());
        for (DynamicProtectedAttributeMapping mapping : mappings) {
            descriptors.add(mapping.getDescriptor());
        }
        return Collections.unmodifiableCollection(descriptors);
    }

    /**
     * 按主体类型和属性物理编码解析映射；映射缺失返回 null，由动态入口决定 fail closed。
     *
     * @param ownerType         所有者类型参数
     * @param physicalFieldCode 物理字段编码参数
     * @return 处理结果
     */
    public DynamicProtectedAttributeMapping findByPhysicalCode(String ownerType, String physicalFieldCode) {
        return byPhysicalCode.get(key(ownerType, physicalFieldCode));
    }

    /**
     * 按主体类型和保护字段编码解析映射；映射缺失返回 null，由动态入口决定 fail closed。
     *
     * @param ownerType 所有者类型参数
     * @param fieldCode 字段编码参数
     * @return 处理结果
     */
    public DynamicProtectedAttributeMapping findByProtectionCode(String ownerType, String fieldCode) {
        return byProtectionCode.get(key(ownerType, fieldCode));
    }

    /**
     * 返回指定主体类型的不可变映射清单。
     *
     * @param ownerType 所有者类型参数
     * @return 结果列表，无匹配记录时为空
     */
    public List<DynamicProtectedAttributeMapping> listByOwnerType(String ownerType) {
        List<DynamicProtectedAttributeMapping> result = new ArrayList<>();
        for (DynamicProtectedAttributeMapping mapping : mappings) {
            if (mapping.getOwnerType().equals(ownerType)) {
                result.add(mapping);
            }
        }
        return Collections.unmodifiableList(result);
    }

    private static DynamicProtectedAttributeMapping parse(JSONObject object, int index) {
        if (object == null) {
            throw new DynamicProtectedAttributeCatalogException("dynamic attribute at index " + index + " is invalid");
        }
        Set<String> unknown = new HashSet<>(object.keySet());
        unknown.removeAll(ATTRIBUTE_FIELDS);
        if (!unknown.isEmpty()) {
            throw new DynamicProtectedAttributeCatalogException("dynamic attribute contains unknown fields");
        }
        String templateCode = required(object, "templateCode", index);
        String ownerType = required(object, "ownerType", index);
        String physicalFieldCode = required(object, "physicalFieldCode", index);
        String entityName = required(object, "entityName", index);
        String fieldName = required(object, "fieldName", index);
        String fieldCode = required(object, "fieldCode", index);
        String purpose = required(object, "purpose", index);
        String normalizer = required(object, "normalizer", index);
        String maskRule = required(object, "maskRule", index);
        String indexType = required(object, "indexType", index);
        if (!"EXACT".equals(indexType)) {
            throw new DynamicProtectedAttributeCatalogException("dynamic attribute index type must be EXACT");
        }
        if (fieldCode.length() > 64) {
            throw new DynamicProtectedAttributeCatalogException("dynamic protection field code exceeds 64 chars");
        }
        // physicalFieldCode 与 fieldName 允许当前值相同，但二者语义不同：前者定位 EAV 行，
        // 后者对齐 PolicyBinding。后续所有读取必须通过对应索引，禁止互相替换。
        validateDescriptor(new ProtectionDescriptor(entityName, fieldName, ownerType, fieldCode,
                purpose, normalizer, maskRule, indexType));
        return new DynamicProtectedAttributeMapping(templateCode, ownerType, physicalFieldCode, entityName,
                fieldName, fieldCode, purpose, normalizer, maskRule, indexType);
    }

    private static void validateDescriptor(ProtectionDescriptor descriptor) {
        if (descriptor == null || StringUtils.isBlank(descriptor.getEntityName())
                || StringUtils.isBlank(descriptor.getFieldName())
                || StringUtils.isBlank(descriptor.getOwnerType())
                || StringUtils.isBlank(descriptor.getFieldCode())
                || StringUtils.isBlank(descriptor.getPurpose())
                || StringUtils.isBlank(descriptor.getNormalizer())
                || StringUtils.isBlank(descriptor.getMaskRule())
                || StringUtils.isBlank(descriptor.getIndexType())
                || !"EXACT".equals(descriptor.getIndexType())) {
            throw new DynamicProtectedAttributeCatalogException("dynamic attribute descriptor is invalid");
        }
    }

    private static void validateRoot(JSONObject configuration) {
        Set<String> unknown = new HashSet<>(configuration.keySet());
        unknown.removeAll(ROOT_FIELDS);
        if (!unknown.isEmpty()) {
            throw new DynamicProtectedAttributeCatalogException("dynamic attribute catalog contains unknown fields");
        }
    }

    private static void validateSupportedMappings(List<DynamicProtectedAttributeMapping> parsed) {
        for (DynamicProtectedAttributeMapping mapping : parsed) {
            if (!ProtectionOwnerType.ORGANIZATION.getCode().equals(mapping.getOwnerType())
                    || !"organization".equals(mapping.getTemplateCode())) {
                throw new DynamicProtectedAttributeCatalogException("unsupported dynamic protection owner or template");
            }
        }
    }

    private void validateStaticOverlap(Map<String, DynamicProtectedAttributeMapping> dynamic,
                                       JsonProtectionDescriptorLoader staticLoader) {
        for (ProtectionDescriptor descriptor : staticLoader.load()) {
            if (dynamic.containsKey(key(descriptor.getOwnerType(), descriptor.getFieldCode()))) {
                throw new DynamicProtectedAttributeCatalogException(
                        "dynamic descriptor duplicates the static protected field catalog");
            }
        }
    }

    private static String required(JSONObject object, String name, int index) {
        String value = object.getString(name);
        if (StringUtils.isBlank(value)) {
            throw new DynamicProtectedAttributeCatalogException(
                    "dynamic attribute field is required at index " + index);
        }
        return value;
    }

    private static JSONObject readJson(String resource) {
        InputStream stream = Thread.currentThread().getContextClassLoader().getResourceAsStream(resource);
        if (stream == null) {
            stream = DynamicProtectedAttributeCatalog.class.getClassLoader().getResourceAsStream(resource);
        }
        if (stream == null) {
            throw new DynamicProtectedAttributeCatalogException("dynamic protected attribute json not found");
        }
        StringBuilder text = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                text.append(line).append('\n');
            }
        } catch (IOException ex) {
            throw new DynamicProtectedAttributeCatalogException("failed to read dynamic protected attribute json", ex);
        }
        try {
            return JSON.parseObject(text.toString());
        } catch (RuntimeException ex) {
            throw new DynamicProtectedAttributeCatalogException("dynamic protected attribute json is invalid", ex);
        }
    }

    private static String key(String ownerType, String fieldCode) {
        return ownerType + ':' + fieldCode;
    }

    private static Set<String> unmodifiableSet(String... values) {
        Set<String> result = new HashSet<>();
        Collections.addAll(result, values);
        return Collections.unmodifiableSet(result);
    }
}
