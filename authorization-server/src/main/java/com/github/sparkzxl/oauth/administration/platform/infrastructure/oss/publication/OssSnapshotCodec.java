package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.github.sparkzxl.oss.OssClientType;
import java.math.BigInteger;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/**
 * 编解码完整运行快照并校验版本、环境、有效期及摘要。
 *
 * @author zhouxinlei
 * @see OssRuntimeSnapshot
 * @since 2026-10-06
 */
public final class OssSnapshotCodec {

    public static final int MAX_BYTES = 1024 * 1024;

    private static final Set<String> PURPOSES =
            keys("AUDIT_ARCHIVE", "AUDIT_QUERY_RESULT", "BUSINESS_ATTACHMENT", "PUBLIC_ASSET");

    private static final Set<String> ROOT =
            keys(
                    "schemaVersion",
                    "publicationVersion",
                    "environment",
                    "validUntil",
                    "configs",
                    "bindings",
                    "sha256",
                    "serviceCode",
                    "tenantScope",
                    "tenantIds");

    private static final Set<String> TARGET =
            keys(
                    "configId",
                    "clientId",
                    "configRevision",
                    "locationRevision",
                    "purpose",
                    "clientType",
                    "endpoint",
                    "region",
                    "domain",
                    "bucketName",
                    "objectPrefix",
                    "readEnabled",
                    "writeEnabled",
                    "secretRef",
                    "uploadTransfer",
                    "authorizedServices",
                    "fileFormat");

    private static final Set<String> BINDING =
            keys(
                    "serviceCode",
                    "scopeType",
                    "scopeId",
                    "purpose",
                    "configId",
                    "bindingRevision",
                    "enabled");

    private static final ObjectMapper JSON =
            new ObjectMapper().enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS);

    /**
     * 完整校验快照文档，任一非法字段均拒绝生效。
     *
     * @param document            已发布配置文档
     * @param expectedEnvironment 期望的消费环境标识
     * @param now                 校验时使用的当前时间
     * @return 完整校验通过的不可变运行快照
     */
    public OssRuntimeSnapshot decode(String document, String expectedEnvironment, Instant now) {
        Map<String, Object> root = read(document);
        exact(root, ROOT);
        if (positive(root, "schemaVersion") != 2) {
            throw invalid();
        }
        String serviceCode = string(root, "serviceCode", 64, false);
        String tenantScope = string(root, "tenantScope", 16, false);
        if (!serviceCode.matches("[a-z][a-z0-9-]{0,63}")
                || !keys("ALL", "SELECTED").contains(tenantScope)) {
            throw invalid();
        }
        Set<String> tenantIds = new TreeSet<>();
        for (Object item : list(root, "tenantIds")) {
            if (!(item instanceof String)
                    || !((String) item).matches("[A-Za-z0-9_.-]{1,100}")
                    || !tenantIds.add((String) item)) {
                throw invalid();
            }
        }
        if (tenantScope.equals("ALL") && !tenantIds.isEmpty()) {
            throw invalid();
        }
        long version = positive(root, "publicationVersion");
        String environment = string(root, "environment", 128, false);
        if (!environment.equals(expectedEnvironment)) {
            throw new IllegalArgumentException("OSS snapshot environment mismatch");
        }
        Instant expiry;
        try {
            expiry = Instant.parse(string(root, "validUntil", 64, false));
        } catch (RuntimeException e) {
            throw invalid();
        }
        if (!expiry.isAfter(now)) {
            throw new IllegalStateException("OSS snapshot has expired");
        }
        String digest = string(root, "sha256", 64, false);
        if (!digest.matches("[0-9a-f]{64}")
                || !MessageDigest.isEqual(
                digest.getBytes(StandardCharsets.US_ASCII),
                sha256(canonical(root)).getBytes(StandardCharsets.US_ASCII))) {
            throw new IllegalArgumentException("OSS snapshot digest mismatch");
        }
        Map<String, OssRuntimeSnapshot.Target> targets = new LinkedHashMap<>();
        Map<String, OssRuntimeSnapshot.Target> ids = new HashMap<>();
        for (Object item : list(root, "configs")) {
            Map<String, Object> t = withUploadTransferDefault(map(item));
            exact(t, TARGET);
            String id = string(t, "configId", 32, false),
                    client = string(t, "clientId", 128, false);
            if (!id.matches("[1-9][0-9]{0,18}")
                    || !client.matches("[A-Za-z0-9][A-Za-z0-9_.-]{0,127}")) {
                throw invalid();
            }
            String purpose = string(t, "purpose", 32, false);
            if (!PURPOSES.contains(purpose)) {
                throw invalid();
            }
            String type = string(t, "clientType", 16, false);
            OssClientType.of(type);
            String endpoint = string(t, "endpoint", 512, false),
                    domain = string(t, "domain", 512, true);
            http(endpoint);
            if (!domain.isEmpty()) {
                http(domain);
            }
            String bucket = string(t, "bucketName", 63, false),
                    prefix = string(t, "objectPrefix", 1024, true);
            if (bucket.length() < 3
                    || !bucket.matches("[a-z0-9][a-z0-9.-]*[a-z0-9]")
                    || bucket.contains("..")) {
                throw invalid();
            }
            if (!prefix.isEmpty()
                    && (!prefix.endsWith("/")
                    || prefix.startsWith("/")
                    || prefix.contains("\\")
                    || prefix.contains("//")
                    || Arrays.asList(prefix.split("/")).contains("..")
                    || Arrays.asList(prefix.split("/")).contains("."))) {
                throw invalid();
            }
            List<String> services = new ArrayList<>();
            for (Object s : list(t, "authorizedServices")) {
                if (!(s instanceof String)
                        || !((String) s).matches("[a-z][a-z0-9-]{0,63}")
                        || services.contains(s)) {
                    throw invalid();
                }
                services.add((String) s);
            }
            if (services.size() != 1 || !services.get(0).equals(serviceCode)) {
                throw invalid();
            }
            List<String> formats = new ArrayList<>();
            for (Object format : list(t, "fileFormat")) {
                if (!(format instanceof String)
                        || !((String) format).matches("[a-z0-9]{1,16}")
                        || formats.contains(format)) {
                    throw invalid();
                }
                formats.add((String) format);
            }
            if (bool(t, "writeEnabled") && formats.isEmpty()) {
                throw invalid();
            }
            OssRuntimeSnapshot.Target target =
                    new OssRuntimeSnapshot.Target(
                            id,
                            client,
                            purpose,
                            type,
                            endpoint,
                            string(t, "region", 64, true),
                            domain,
                            bucket,
                            prefix,
                            string(t, "secretRef", 512, false),
                            positive(t, "configRevision"),
                            positive(t, "locationRevision"),
                            bool(t, "readEnabled"),
                            bool(t, "writeEnabled"),
                            uploadTransfer(t),
                            services,
                            formats);
            if (targets.put(client, target) != null || ids.put(id, target) != null) {
                throw invalid();
            }
        }
        Map<String, OssRuntimeSnapshot.Binding> bindings = new LinkedHashMap<>();
        for (Object item : list(root, "bindings")) {
            Map<String, Object> b = map(item);
            exact(b, BINDING);
            String service = string(b, "serviceCode", 64, false),
                    type = string(b, "scopeType", 16, false),
                    scope = string(b, "scopeId", 128, false);
            String purpose = string(b, "purpose", 32, false), id = string(b, "configId", 32, false);
            if (!(type.equals("PLATFORM") && scope.equals("PLATFORM")
                    || type.equals("TENANT") && !scope.equals("*"))
                    || !PURPOSES.contains(purpose)) {
                throw invalid();
            }
            if (!service.equals(serviceCode)
                    || (type.equals("TENANT")
                    && tenantScope.equals("SELECTED")
                    && !tenantIds.contains(scope))) {
                throw invalid();
            }
            positive(b, "bindingRevision");
            OssRuntimeSnapshot.Target target = ids.get(id);
            if (target == null
                    || !target.getPurpose().equals(purpose)
                    || !target.authorizes(service)) {
                throw invalid();
            }
            if (bindings.put(
                    OssRuntimeSnapshot.bindingKey(service, type, scope, purpose),
                    new OssRuntimeSnapshot.Binding(id, bool(b, "enabled")))
                    != null) {
                throw invalid();
            }
        }
        return new OssRuntimeSnapshot(
                version,
                environment,
                expiry,
                digest,
                targets,
                bindings,
                serviceCode,
                tenantScope,
                tenantIds);
    }

    /**
     * 基于规范化内容计算摘要并输出完整文档。
     *
     * @param payload 不含摘要的完整快照内容
     * @return 包含规范化 SHA-256 摘要的完整配置文档
     */
    public String encode(Map<String, Object> payload) {
        Map<String, Object> root = new LinkedHashMap<>(payload);
        root.remove("sha256");
        root.put("sha256", sha256(canonical(root)));
        try {
            return JSON.writeValueAsString(normalize(root));
        } catch (Exception e) {
            throw invalid();
        }
    }

    /**
     * 读取配置文档，拒绝过大或非法文档。
     *
     * @param document 已发布配置文档
     * @return 解析得到的根配置结构
     */
    public Map<String, Object> read(String document) {
        if (document == null || document.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw invalid();
        }
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        options.setMaxAliasesForCollections(0);
        options.setNestingDepthLimit(24);
        options.setCodePointLimit(MAX_BYTES);
        try {
            return map(new Yaml(new SafeConstructor(options)).load(document));
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Invalid OSS snapshot document");
        }
    }

    private static byte[] canonical(Map<String, Object> root) {
        Map<String, Object> content = new LinkedHashMap<>(root);
        content.remove("sha256");
        try {
            return JSON.writeValueAsBytes(normalize(content));
        } catch (Exception e) {
            throw invalid();
        }
    }

    private static Object normalize(Object value) {
        if (value instanceof Map) {
            TreeMap<String, Object> sorted = new TreeMap<>();
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
                if (!(entry.getKey() instanceof String)) {
                    throw invalid();
                }
                String key = (String) entry.getKey();
                Object child = normalize(entry.getValue());
                if (key.equals("configs") && child instanceof List) {
                    ((List<Map<String, Object>>) child)
                            .sort(Comparator.comparing(m -> String.valueOf(m.get("clientId"))));
                }
                if (key.equals("bindings") && child instanceof List) {
                    ((List<Map<String, Object>>) child)
                            .sort(
                                    Comparator.comparing(
                                            m ->
                                                    String.valueOf(m.get("serviceCode"))
                                                            + "\u0000"
                                                            + m.get("scopeType")
                                                            + "\u0000"
                                                            + m.get("scopeId")
                                                            + "\u0000"
                                                            + m.get("purpose")));
                }
                if ((key.equals("authorizedServices")
                        || key.equals("tenantIds")
                        || key.equals("fileFormat"))
                        && child instanceof List) {
                    ((List<String>) child).sort(Comparator.naturalOrder());
                }
                sorted.put(key, child);
            }
            return sorted;
        }
        if (value instanceof List) {
            List<Object> list = new ArrayList<>();
            for (Object item : (List<?>) value) {
                list.add(normalize(item));
            }
            return list;
        }
        if (value == null
                || value instanceof String
                || value instanceof Boolean
                || value instanceof Byte
                || value instanceof Short
                || value instanceof Integer
                || value instanceof Long
                || value instanceof BigInteger) {
            return value;
        }
        throw invalid();
    }

    private static String sha256(byte[] bytes) {
        try {
            StringBuilder text = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-256").digest(bytes)) {
                text.append(String.format("%02x", b & 255));
            }
            return text.toString();
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 is unavailable");
        }
    }

    /**
     * 历史发布文档缺 uploadTransfer 键时按 auto 补全，保持旧快照可继续解码。
     *
     * @param source 规范化后的目标字段集
     * @return 含 uploadTransfer 的字段集
     */
    private static Map<String, Object> withUploadTransferDefault(Map<String, Object> source) {
        if (source.containsKey("uploadTransfer")) {
            return source;
        }
        Map<String, Object> patched = new LinkedHashMap<>(source);
        patched.put(
                "uploadTransfer",
                com.github.sparkzxl.oauth.administration.platform.domain.model.oss
                        .OssUploadTransferEnum.AUTO.getCode());
        return patched;
    }

    /**
     * 读取并校验目标上传传输方式编码。
     *
     * @param t 目标字段集
     * @return 合法编码（auto/relay/direct）
     */
    private static String uploadTransfer(Map<String, Object> t) {
        String value = string(t, "uploadTransfer", 16, false);
        com.github.sparkzxl.oauth.administration.platform.domain.model.oss
                .OssUploadTransferEnum.fromCode(value);
        return value;
    }

    private static void exact(Map<String, Object> map, Set<String> names) {
        if (!map.keySet().equals(names)) {
            throw invalid();
        }
    }

    private static Set<String> keys(String... values) {
        return new HashSet<>(Arrays.asList(values));
    }

    private static Map<String, Object> map(Object value) {
        if (!(value instanceof Map)) {
            throw invalid();
        }
        for (Object key : ((Map<?, ?>) value).keySet()) {
            if (!(key instanceof String)) {
                throw invalid();
            }
        }
        return (Map<String, Object>) value;
    }

    private static List<?> list(Map<String, Object> map, String name) {
        Object value = map.get(name);
        if (!(value instanceof List) || ((List<?>) value).size() > 10000) {
            throw invalid();
        }
        return (List<?>) value;
    }

    private static String string(Map<String, Object> map, String name, int limit, boolean empty) {
        Object value = map.get(name);
        if (!(value instanceof String)) {
            throw invalid();
        }
        String text = (String) value;
        if (text.length() > limit
                || (!empty && text.trim().isEmpty())
                || !text.equals(text.trim())
                || text.indexOf('\u0000') >= 0) {
            throw invalid();
        }
        return text;
    }

    private static long positive(Map<String, Object> map, String name) {
        Object value = map.get(name);
        if (!(value instanceof Integer || value instanceof Long || value instanceof BigInteger)) {
            throw invalid();
        }
        BigInteger number = new BigInteger(value.toString());
        if (number.signum() <= 0 || number.bitLength() > 63) {
            throw invalid();
        }
        return number.longValue();
    }

    private static boolean bool(Map<String, Object> map, String name) {
        Object value = map.get(name);
        if (!(value instanceof Boolean)) {
            throw invalid();
        }
        return (Boolean) value;
    }

    private static void http(String value) {
        try {
            URI uri = URI.create(value);
            if (!("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))
                    || uri.getHost() == null
                    || uri.getUserInfo() != null
                    || uri.getQuery() != null
                    || uri.getFragment() != null) {
                throw invalid();
            }
        } catch (RuntimeException e) {
            throw invalid();
        }
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("Invalid OSS snapshot schema");
    }
}
