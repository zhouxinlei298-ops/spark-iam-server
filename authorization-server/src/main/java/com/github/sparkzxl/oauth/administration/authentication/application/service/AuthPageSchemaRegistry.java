package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 认证页品牌配置 Schema 注册表
 * </p>
 * <p>
 * B2/B3 仍只开放声明式白名单字段。所有输入先经过字段、组件、变体和 Props 校验，再合并平台默认值。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-30 01:00:00
 */
@Component
public class AuthPageSchemaRegistry {

    public static final String SCHEMA_VERSION = "2026-11";
    private static final Set<String> SUPPORTED_SCHEMA_VERSIONS = unmodifiable("2026-09", "2026-10", "2026-11");

    private static final Set<String> ROOT_FIELDS = unmodifiable("schemaVersion", "base", "pages");
    private static final Set<String> BASE_FIELDS = unmodifiable("displayName", "logoAssetId", "tokens", "layout", "content", "slots");
    private static final Set<String> PAGE_FIELDS = unmodifiable("tokens", "layout", "content", "slots");
    private static final Set<String> PAGE_NAMES = unmodifiable("login", "consent", "mfa", "register", "forgotPassword");
    private static final Set<String> TOKEN_FIELDS = unmodifiable("primaryColor", "accentColor", "surfaceAlpha", "radius", "density", "typography", "topBarColor");
    private static final Set<String> LAYOUT_FIELDS = unmodifiable("variant", "background");
    private static final Set<String> BACKGROUND_FIELDS = unmodifiable("kind", "preset", "assetId", "darkAssetId");
    private static final Set<String> CONTENT_LANGUAGES = unmodifiable("zh-CN", "en-US");
    private static final Set<String> CONTENT_FIELDS = unmodifiable("login.title", "login.description", "footer.copyright");
    private static final Set<String> LAYOUTS = unmodifiable("CENTERED", "SPLIT", "MINIMAL", "COMPACT", "SHOWCASE", "PORTAL_FORM");
    private static final Set<String> BACKGROUNDS = unmodifiable("CALM_BLUE", "AURORA", "GRAPHITE", "SUNRISE", "MIDNIGHT", "PORTAL_BLUE");
    private static final String PORTAL_FORM_LAYOUT = "PORTAL_FORM";

    private static final String DEFAULT_DISPLAY_NAME = "Apollo Identity";
    private static final String DEFAULT_TITLE = "统一身份登录";
    private static final String DEFAULT_DESCRIPTION = "使用统一身份继续访问授权应用";
    private static final String DEFAULT_PRIMARY_COLOR = "#2563eb";
    private static final String DEFAULT_ACCENT_COLOR = "#0f766e";
    private static final AuthPageComponentRegistry COMPONENTS = new AuthPageComponentRegistry();

    private static ObjectNode baseSchema() {
        ObjectNode schema = objectSchema();
        ObjectNode properties = schema.putObject("properties");
        properties.set("displayName", safeTextSchema(80));
        properties.set("logoAssetId", JsonNodeFactory.instance.objectNode().put("type", "integer").put("minimum", 1));

        ObjectNode tokens = objectSchema();
        ObjectNode tokenProperties = tokens.putObject("properties");
        tokenProperties.set("primaryColor", stringSchema(7, 7).put("pattern", "^#[0-9a-fA-F]{6}$"));
        tokenProperties.set("accentColor", stringSchema(7, 7).put("pattern", "^#[0-9a-fA-F]{6}$"));
        tokenProperties.set("surfaceAlpha", JsonNodeFactory.instance.objectNode().put("type", "number").put("minimum", 0.8).put("maximum", 1));
        tokenProperties.set("radius", enumSchema(unmodifiable("SMALL", "MEDIUM", "LARGE")));
        tokenProperties.set("density", enumSchema(unmodifiable("COMFORTABLE", "COMPACT")));
        tokenProperties.set("typography", enumSchema(unmodifiable("SYSTEM", "MODERN")));
        tokenProperties.set("topBarColor", stringSchema(7, 7).put("pattern", "^#[0-9a-fA-F]{6}$"));
        properties.set("tokens", tokens);

        ObjectNode background = objectSchema();
        ObjectNode backgroundProperties = background.putObject("properties");
        backgroundProperties.set("kind", enumSchema(unmodifiable("PRESET", "ASSET")));
        backgroundProperties.set("preset", enumSchema(BACKGROUNDS));
        backgroundProperties.set("assetId", JsonNodeFactory.instance.objectNode().put("type", "integer").put("minimum", 1));
        backgroundProperties.set("darkAssetId", JsonNodeFactory.instance.objectNode().put("type", "integer").put("minimum", 1));
        ObjectNode layout = objectSchema();
        ObjectNode layoutProperties = layout.putObject("properties");
        layoutProperties.set("variant", enumSchema(LAYOUTS));
        layoutProperties.set("background", background);
        properties.set("layout", layout);

        ObjectNode chineseContent = objectSchema();
        ObjectNode chineseProperties = chineseContent.putObject("properties");
        chineseProperties.set("login.title", safeTextSchema(60));
        chineseProperties.set("login.description", safeTextSchema(160));
        chineseProperties.set("footer.copyright", safeTextSchema(40));
        ObjectNode content = objectSchema();
        ObjectNode contentProperties = content.putObject("properties");
        contentProperties.set("zh-CN", chineseContent);
        contentProperties.set("en-US", chineseContent.deepCopy());
        properties.set("content", content);
        properties.set("slots", objectSchema().put("description", "按 AuthPageComponentRegistry 校验组件、变体与 Props"));
        return schema;
    }

    /**
     * 读取平台默认配置
     *
     * @return 当前 Schema 的默认配置
     */
    public ObjectNode defaults() {
        ObjectNode empty = JsonNodeFactory.instance.objectNode();
        empty.put("schemaVersion", SCHEMA_VERSION);
        return validateAndNormalize(empty);
    }

    private static ObjectNode pagesSchema() {
        ObjectNode schema = objectSchema();
        ObjectNode properties = schema.putObject("properties");
        for (String page : PAGE_NAMES) {
            ObjectNode item = objectSchema();
            ObjectNode fields = item.putObject("properties");
            fields.set("tokens", baseSchema().path("properties").path("tokens"));
            fields.set("layout", baseSchema().path("properties").path("layout"));
            fields.set("content", baseSchema().path("properties").path("content"));
            fields.set("slots", objectSchema().put("description", "按 AuthPageComponentRegistry 校验"));
            properties.set(page, item);
        }
        return schema;
    }

    private static ObjectNode normalizePage(JsonNode value, String page, String baseVariant, boolean baseAsidePresent) {
        ObjectNode source = optionalObject(value, "pages." + page, PAGE_FIELDS);
        ObjectNode result = JsonNodeFactory.instance.objectNode();
        String resolvedVariant = baseVariant;
        boolean asidePresent = baseAsidePresent;
        if (source.has("tokens")) {
            ObjectNode tokens = optionalObject(source.get("tokens"), "pages." + page + ".tokens", TOKEN_FIELDS);
            ObjectNode normalized = result.putObject("tokens");
            if (tokens.has("primaryColor")) {
                String color = hexColor(tokens.get("primaryColor"), null);
                requireAccessibleColor(color);
                normalized.put("primaryColor", color);
            }
            if (tokens.has("accentColor")) {
                String color = hexColor(tokens.get("accentColor"), null);
                requireAccessibleColor(color);
                normalized.put("accentColor", color);
            }
            if (tokens.has("topBarColor")) {
                String color = hexColor(tokens.get("topBarColor"), null, "topBarColor");
                if (color != null) {
                    requireReadableTopBarColor(color);
                    normalized.put("topBarColor", color);
                }
            }
            if (tokens.has("surfaceAlpha"))
                normalized.put("surfaceAlpha", decimal(tokens.get("surfaceAlpha"), "surfaceAlpha", 0.80d, 1.0d, 0.93d));
            if (tokens.has("radius"))
                normalized.put("radius", enumValue(tokens.get("radius"), unmodifiable("SMALL", "MEDIUM", "LARGE"), "radius", "MEDIUM"));
            if (tokens.has("density"))
                normalized.put("density", enumValue(tokens.get("density"), unmodifiable("COMFORTABLE", "COMPACT"), "density", "COMFORTABLE"));
            if (tokens.has("typography"))
                normalized.put("typography", enumValue(tokens.get("typography"), unmodifiable("SYSTEM", "MODERN"), "typography", "SYSTEM"));
        }
        if (source.has("layout")) {
            ObjectNode layout = optionalObject(source.get("layout"), "pages." + page + ".layout", LAYOUT_FIELDS);
            ObjectNode normalized = result.putObject("layout");
            if (layout.has("variant")) {
                resolvedVariant = enumValue(layout.get("variant"), LAYOUTS, "layout.variant", "CENTERED");
                normalized.put("variant", resolvedVariant);
            }
            if (layout.has("background")) {
                ObjectNode background = optionalObject(layout.get("background"), "pages." + page + ".layout.background", BACKGROUND_FIELDS);
                ObjectNode target = normalized.putObject("background");
                String kind = enumValue(background.get("kind"), unmodifiable("PRESET", "ASSET"), "background.kind", "PRESET");
                target.put("kind", kind).put("preset", enumValue(background.get("preset"), BACKGROUNDS, "background.preset", "CALM_BLUE"));
                if ("ASSET".equals(kind)) {
                    target.put("assetId", positiveLong(background.get("assetId"), "background.assetId"));
                    if (background.hasNonNull("darkAssetId")) {
                        target.put("darkAssetId", positiveLong(background.get("darkAssetId"), "background.darkAssetId"));
                    }
                }
            }
        }
        if (source.has("content")) result.set("content", normalizeContentOverride(source.get("content"), page));
        if (source.has("slots")) {
            ObjectNode slots = normalizeSlots(source.get("slots"), "pages." + page + ".slots");
            if (slots.has("aside")) asidePresent = hasEntries(slots.get("aside"));
            result.set("slots", slots);
        }
        requirePortalLayoutHasNoAside(resolvedVariant, asidePresent, "pages." + page + ".slots.aside");
        return result;
    }

    private static ObjectNode normalizeContentOverride(JsonNode value, String page) {
        ObjectNode source = optionalObject(value, "pages." + page + ".content", CONTENT_LANGUAGES);
        ObjectNode target = JsonNodeFactory.instance.objectNode();
        for (String language : CONTENT_LANGUAGES) {
            if (!source.has(language)) continue;
            ObjectNode messages = optionalObject(source.get(language), "content." + language, CONTENT_FIELDS);
            ObjectNode normalized = target.putObject(language);
            for (String key : CONTENT_FIELDS)
                if (messages.has(key))
                    normalized.put(key, text(messages.get(key), key, "login.description".equals(key) ? 160 : key.startsWith("footer") ? 40 : 60, null));
        }
        return target;
    }

    private static boolean hasEntries(JsonNode value) {
        return value != null && value.isArray() && value.size() > 0;
    }

    private static void requirePortalLayoutHasNoAside(String variant, boolean asidePresent, String path) {
        if (PORTAL_FORM_LAYOUT.equals(variant) && asidePresent) {
            throw new IllegalArgumentException(path + " 不被 PORTAL_FORM 布局支持，请先移除侧栏组件");
        }
    }

    private static ObjectNode normalizeSlots(JsonNode value, String path) {
        ObjectNode source = optionalObject(value, path, COMPONENTS.slots());
        ObjectNode target = JsonNodeFactory.instance.objectNode();
        for (String slot : COMPONENTS.slots()) {
            if (!source.has(slot)) continue;
            JsonNode entries = source.get(slot);
            if (!entries.isArray() || entries.size() > 4) throw new IllegalArgumentException(path + "." + slot + " 必须是最多四项的数组");
            ArrayNode normalized = target.putArray(slot);
            for (JsonNode entry : entries) normalized.add(COMPONENTS.validate(slot, entry));
        }
        return target;
    }

    private static double decimal(JsonNode value, String field, double min, double max, double defaultValue) {
        if (value == null) return defaultValue;
        if (!value.isNumber() || value.asDouble() < min || value.asDouble() > max)
            throw new IllegalArgumentException(field + " 取值不受支持");
        return value.decimalValue().setScale(2, java.math.RoundingMode.HALF_UP).doubleValue();
    }

    private static long positiveLong(JsonNode value, String field) {
        if (value == null || !value.isIntegralNumber() || value.asLong() < 1) throw new IllegalArgumentException(field + " 必须是正整数");
        return value.asLong();
    }

    /**
     * 校验并规范化品牌配置
     *
     * @param request 管理端提交的配置
     * @return 合并平台默认值后的完整配置
     * @throws IllegalArgumentException 配置包含未知字段或非法值时抛出
     */
    public ObjectNode validateAndNormalize(JsonNode request) {
        if (request == null || !request.isObject()) {
            throw new IllegalArgumentException("认证页品牌配置必须是 JSON 对象");
        }
        requireFields(request, ROOT_FIELDS, "认证页品牌配置");
        String schemaVersion = requiredText(request.get("schemaVersion"), "schemaVersion", 32);
        if (!SUPPORTED_SCHEMA_VERSIONS.contains(schemaVersion)) {
            throw new IllegalArgumentException("认证页品牌 Schema 版本不受支持");
        }

        ObjectNode result = JsonNodeFactory.instance.objectNode();
        result.put("schemaVersion", SCHEMA_VERSION);
        ObjectNode base = result.putObject("base");
        ObjectNode sourceBase = optionalObject(request.get("base"), "base", BASE_FIELDS);
        base.put("displayName", text(sourceBase.get("displayName"), "displayName", 80, DEFAULT_DISPLAY_NAME));
        if (sourceBase.has("logoAssetId")) base.put("logoAssetId", positiveLong(sourceBase.get("logoAssetId"), "logoAssetId"));

        ObjectNode sourceTokens = optionalObject(baseSource(sourceBase, "tokens"), "base.tokens", TOKEN_FIELDS);
        ObjectNode tokens = base.putObject("tokens");
        String primaryColor = hexColor(sourceTokens.get("primaryColor"), DEFAULT_PRIMARY_COLOR);
        requireAccessibleColor(primaryColor);
        tokens.put("primaryColor", primaryColor);
        String accentColor = hexColor(sourceTokens.get("accentColor"), DEFAULT_ACCENT_COLOR);
        requireAccessibleColor(accentColor);
        tokens.put("accentColor", accentColor);
        // 顶部栏底色可选：缺省 / 空串 = 不覆盖，公开页顶部栏回落到与底栏同色的平台默认值。
        String topBarColor = hexColor(sourceTokens.get("topBarColor"), null, "topBarColor");
        if (topBarColor != null) {
            requireReadableTopBarColor(topBarColor);
            tokens.put("topBarColor", topBarColor);
        }
        tokens.put("surfaceAlpha", decimal(sourceTokens.get("surfaceAlpha"), "surfaceAlpha", 0.80d, 1.0d, 0.93d));
        tokens.put("radius", enumValue(sourceTokens.get("radius"), unmodifiable("SMALL", "MEDIUM", "LARGE"), "radius", "MEDIUM"));
        tokens.put("density", enumValue(sourceTokens.get("density"), unmodifiable("COMFORTABLE", "COMPACT"), "density", "COMFORTABLE"));
        tokens.put("typography", enumValue(sourceTokens.get("typography"), unmodifiable("SYSTEM", "MODERN"), "typography", "SYSTEM"));

        ObjectNode sourceLayout = optionalObject(baseSource(sourceBase, "layout"), "base.layout", LAYOUT_FIELDS);
        ObjectNode layout = base.putObject("layout");
        String variant = enumValue(sourceLayout.get("variant"), LAYOUTS, "base.layout.variant", "CENTERED");
        layout.put("variant", variant);
        ObjectNode sourceBackground = optionalObject(baseSource(sourceLayout, "background"),
                "base.layout.background", BACKGROUND_FIELDS);
        ObjectNode background = layout.putObject("background");
        String kind = enumValue(sourceBackground.get("kind"), unmodifiable("PRESET", "ASSET"),
                "base.layout.background.kind", "PRESET");
        String preset = enumValue(sourceBackground.get("preset"), BACKGROUNDS,
                "base.layout.background.preset", "CALM_BLUE");
        background.put("kind", kind);
        background.put("preset", preset);
        if ("ASSET".equals(kind)) {
            background.put("assetId", positiveLong(sourceBackground.get("assetId"), "background.assetId"));
            if (sourceBackground.hasNonNull("darkAssetId")) {
                background.put("darkAssetId", positiveLong(sourceBackground.get("darkAssetId"), "background.darkAssetId"));
            }
        }

        ObjectNode sourceContent = optionalObject(baseSource(sourceBase, "content"), "base.content", CONTENT_LANGUAGES);
        ObjectNode sourceChinese = optionalObject(baseSource(sourceContent, "zh-CN"),
                "base.content.zh-CN", CONTENT_FIELDS);
        ObjectNode content = base.putObject("content");
        ObjectNode chinese = content.putObject("zh-CN");
        chinese.put("login.title", text(sourceChinese.get("login.title"), "login.title", 60, DEFAULT_TITLE));
        chinese.put("login.description", text(sourceChinese.get("login.description"),
                "login.description", 160, DEFAULT_DESCRIPTION));
        chinese.put("footer.copyright", text(sourceChinese.get("footer.copyright"), "footer.copyright", 40, "Apollo Identity"));
        ObjectNode sourceEnglish = optionalObject(baseSource(sourceContent, "en-US"), "base.content.en-US", CONTENT_FIELDS);
        ObjectNode english = content.putObject("en-US");
        english.put("login.title", text(sourceEnglish.get("login.title"), "en-US.login.title", 60, "Sign in"));
        english.put("login.description", text(sourceEnglish.get("login.description"), "en-US.login.description", 160, "Continue with your identity"));
        english.put("footer.copyright", text(sourceEnglish.get("footer.copyright"), "en-US.footer.copyright", 40, "Apollo Identity"));
        ObjectNode baseSlots = normalizeSlots(baseSource(sourceBase, "slots"), "base.slots");
        requirePortalLayoutHasNoAside(variant, hasEntries(baseSlots.get("aside")), "base.slots.aside");
        base.set("slots", baseSlots);
        ObjectNode pages = result.putObject("pages");
        ObjectNode sourcePages = optionalObject(request.get("pages"), "pages", PAGE_NAMES);
        boolean baseAsidePresent = hasEntries(baseSlots.get("aside"));
        for (String page : PAGE_NAMES) {
            if (sourcePages.has(page)) pages.set(page, normalizePage(sourcePages.get(page), page, variant, baseAsidePresent));
        }
        return result;
    }

    /**
     * 获取平台注册的布局枚举。
     *
     * @return 不可变布局列表
     */
    public List<String> layouts() {
        return Collections.unmodifiableList(Arrays.asList("CENTERED", "SPLIT", "MINIMAL", "COMPACT", "SHOWCASE", "PORTAL_FORM"));
    }

    private static ObjectNode objectSchema() {
        ObjectNode schema = JsonNodeFactory.instance.objectNode();
        schema.put("type", "object");
        schema.put("additionalProperties", false);
        return schema;
    }

    private static ObjectNode stringSchema(int minLength, int maxLength) {
        ObjectNode schema = JsonNodeFactory.instance.objectNode();
        schema.put("type", "string");
        schema.put("minLength", minLength);
        schema.put("maxLength", maxLength);
        return schema;
    }

    private static ObjectNode safeTextSchema(int maxLength) {
        return stringSchema(1, maxLength).put("pattern", "^[^<>\\u0000-\\u001F]+$");
    }

    private static ObjectNode enumSchema(String value) {
        return enumSchema(Collections.singleton(value));
    }

    private static ObjectNode enumSchema(Set<String> values) {
        ObjectNode schema = stringSchema(1, 64);
        ArrayNode enumValues = schema.putArray("enum");
        values.forEach(enumValues::add);
        return schema;
    }

    private static void required(ObjectNode schema, String field) {
        schema.putArray("required").add(field);
    }

    private static JsonNode baseSource(ObjectNode source, String field) {
        return source == null ? null : source.get(field);
    }

    private static ObjectNode optionalObject(JsonNode value, String path, Set<String> allowedFields) {
        if (value == null) {
            return JsonNodeFactory.instance.objectNode();
        }
        if (!value.isObject()) {
            throw new IllegalArgumentException(path + " 必须是 JSON 对象");
        }
        requireFields(value, allowedFields, path);
        return (ObjectNode) value;
    }

    private static void requireFields(JsonNode value, Set<String> allowedFields, String path) {
        Iterator<String> fields = value.fieldNames();
        while (fields.hasNext()) {
            String field = fields.next();
            if (!allowedFields.contains(field)) {
                throw new IllegalArgumentException(path + " 包含未知字段: " + field);
            }
        }
    }

    private static String requiredText(JsonNode value, String field, int maxLength) {
        String result = text(value, field, maxLength, null);
        if (result == null) {
            throw new IllegalArgumentException("缺少 " + field);
        }
        return result;
    }

    private static String text(JsonNode value, String field, int maxLength, String defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        if (!value.isTextual()) {
            throw new IllegalArgumentException(field + " 必须是字符串");
        }
        String result = value.asText().trim();
        if (result.isEmpty()
                || result.codePointCount(0, result.length()) > maxLength
                || result.chars().anyMatch(character -> character < 0x20)
                || result.contains("<") || result.contains(">")) {
            throw new IllegalArgumentException(field + " 内容非法");
        }
        return result;
    }

    private static String enumValue(JsonNode value, Set<String> allowedValues, String field, String defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        String result = text(value, field, 64, null);
        if (result == null || !allowedValues.contains(result)) {
            throw new IllegalArgumentException(field + " 取值不受支持");
        }
        return result;
    }

    private static String hexColor(JsonNode value, String defaultValue) {
        return hexColor(value, defaultValue, "primaryColor");
    }

    /**
     * 读取 HEX 颜色；空白视为未提供（返回默认值）。
     *
     * @param value        原始节点
     * @param defaultValue 缺省值，可为 {@code null}
     * @param fieldName    报错时使用的字段名
     * @return 规范化后的 {@code #rrggbb}，未提供时为 {@code defaultValue}
     */
    private static String hexColor(JsonNode value, String defaultValue, String fieldName) {
        if (value == null) {
            return defaultValue;
        }
        String color = text(value, fieldName, 7, null);
        if (color == null || color.trim().isEmpty()) {
            return defaultValue;
        }
        if (!color.matches("#[0-9a-fA-F]{6}")) {
            throw new IllegalArgumentException(fieldName + " 必须是 #RRGGBB HEX 颜色");
        }
        return color.toLowerCase(Locale.ROOT);
    }

    /**
     * 顶部栏底色必须能与「白色文字」或「深色文字」其中之一达到 4.5:1
     * （公开页按底色亮度自动选择墨色，因此不要求与白色文本达标）。
     *
     * @param color 规范化后的 {@code #rrggbb}
     */
    private static void requireReadableTopBarColor(String color) {
        int red = Integer.parseInt(color.substring(1, 3), 16);
        int green = Integer.parseInt(color.substring(3, 5), 16);
        int blue = Integer.parseInt(color.substring(5, 7), 16);
        double withWhiteText = contrastRatio(red, green, blue, 255, 255, 255);
        double withDarkText = contrastRatio(red, green, blue, 29, 33, 41);
        if (Math.max(withWhiteText, withDarkText) < 4.5d) {
            throw new IllegalArgumentException("topBarColor 与白色或深色文本的对比度均不足 4.5:1");
        }
    }

    /**
     * 获取平台注册的背景预设枚举。
     *
     * @return 不可变背景预设列表
     */
    public List<String> backgrounds() {
        return Collections.unmodifiableList(Arrays.asList("CALM_BLUE", "AURORA", "GRAPHITE", "SUNRISE", "MIDNIGHT", "PORTAL_BLUE"));
    }

    /**
     * 获取供管理端能力发现使用的 JSON Schema。
     * <p>
     * 该 Schema 与 {@link #validateAndNormalize(JsonNode)} 使用相同的字段白名单；
     * 对比度等需要颜色计算的语义规则仍由服务端校验器最终裁决。
     *
     * @return 当前版本的严格 JSON Schema
     */
    public ObjectNode schema() {
        ObjectNode schema = objectSchema();
        schema.put("$schema", "https://json-schema.org/draft/2020-12/schema");
        schema.put("title", "Apollo 租户认证页品牌配置");
        required(schema, "schemaVersion");
        ObjectNode properties = schema.putObject("properties");
        properties.set("schemaVersion", stringSchema(1, 32).put("const", SCHEMA_VERSION));
        properties.set("base", baseSchema());
        properties.set("pages", pagesSchema());
        return schema;
    }

    private static void requireAccessibleColor(String color) {
        int red = Integer.parseInt(color.substring(1, 3), 16);
        int green = Integer.parseInt(color.substring(3, 5), 16);
        int blue = Integer.parseInt(color.substring(5, 7), 16);
        double contrast = contrastRatio(red, green, blue, 255, 255, 255);
        if (contrast < 4.5d) {
            throw new IllegalArgumentException("primaryColor 与白色文本对比度不足 4.5:1");
        }
    }

    private static double contrastRatio(int firstRed, int firstGreen, int firstBlue,
                                        int secondRed, int secondGreen, int secondBlue) {
        double firstLuminance = relativeLuminance(firstRed, firstGreen, firstBlue);
        double secondLuminance = relativeLuminance(secondRed, secondGreen, secondBlue);
        double lighter = Math.max(firstLuminance, secondLuminance);
        double darker = Math.min(firstLuminance, secondLuminance);
        return (lighter + 0.05d) / (darker + 0.05d);
    }

    private static double relativeLuminance(int red, int green, int blue) {
        return 0.2126d * channel(red) + 0.7152d * channel(green) + 0.0722d * channel(blue);
    }

    private static double channel(int value) {
        double normalized = value / 255.0d;
        return normalized <= 0.03928d
                ? normalized / 12.92d
                : Math.pow((normalized + 0.055d) / 1.055d, 2.4d);
    }

    private static Set<String> unmodifiable(String... values) {
        return Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(values)));
    }

}
