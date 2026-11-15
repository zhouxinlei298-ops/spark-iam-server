package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import lombok.Getter;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 认证页平台组件注册表
 * </p>
 * <p>
 * 核心认证组件不在本注册表中，永远由认证状态机渲染；本表仅列出可组合的装饰组件。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-30 01:00:00
 */
@Component
public class AuthPageComponentRegistry {

    private static final List<ComponentDefinition> COMPONENTS = Arrays.asList(
            new ComponentDefinition("header", "BRAND_HEADER", Arrays.asList("TITLE_DESCRIPTION", "LOGO_TITLE"), true, false,
                    allowed("displayName", "title", "description")),
            new ComponentDefinition("aside", "BRAND_INTRO", Arrays.asList("BULLETS", "STATEMENT"), true, false,
                    allowed("title", "description")),
            new ComponentDefinition("preForm", "SECURITY_NOTICE", Collections.singletonList("STANDARD"), true, true,
                    allowed("description")),
            new ComponentDefinition("postForm", "HELP_LINK", Arrays.asList("TEXT", "BUTTON"), true, false,
                    allowed("text", "target")),
            new ComponentDefinition("postForm", "TERMS_LINK", Collections.singletonList("TEXT"), true, false,
                    allowed("text", "target")),
            new ComponentDefinition("footer", "FOOTER_LINKS", Arrays.asList("COMPACT", "STACKED"), true, false,
                    allowed("copyright")));

    private static String string(JsonNode value, String name, int max) {
        if (value == null || !value.isTextual()) throw new IllegalArgumentException(name + " 必须是字符串");
        String out = value.asText().trim();
        if (out.isEmpty() || out.codePointCount(0, out.length()) > max || out.contains("<") || out.contains(">") || out.chars().anyMatch(character -> character < 0x20)) {
            throw new IllegalArgumentException(name + " 内容非法");
        }
        return out;
    }

    private static Set<String> allowed(String... values) {
        return Collections.unmodifiableSet(new java.util.LinkedHashSet<>(Arrays.asList(values)));
    }

    /**
     * 查询平台注册组件
     *
     * @return 只读组件定义列表
     */
    public List<ComponentDefinition> components() {
        return Collections.unmodifiableList(COMPONENTS);
    }

    /**
     * 查询品牌头组件
     *
     * @return 品牌头定义
     */
    public ComponentDefinition brandHeader() {
        return COMPONENTS.get(0);
    }

    /**
     * 槽位。
     *
     * @return 结果列表，无匹配记录时为空
     */
    public Set<String> slots() {
        return allowed("header", "aside", "preForm", "postForm", "footer");
    }

    /**
     * 校验。
     *
     * @param slot  slot参数
     * @param input input参数
     * @return 处理结果
     */
    public ObjectNode validate(String slot, JsonNode input) {
        if (input == null || !input.isObject()) throw new IllegalArgumentException("槽位组件必须是 JSON 对象");
        ObjectNode object = (ObjectNode) input;
        java.util.Iterator<String> fields = object.fieldNames();
        while (fields.hasNext()) {
            String name = fields.next();
            if (!allowed("component", "variant", "props", "locked").contains(name))
                throw new IllegalArgumentException("槽位组件包含未知字段: " + name);
        }
        String component = string(object.get("component"), "component", 40);
        String variant = string(object.get("variant"), "variant", 40);
        ComponentDefinition definition = null;
        for (ComponentDefinition candidate : COMPONENTS)
            if (candidate.slot.equals(slot) && candidate.component.equals(component)) {
                definition = candidate;
                break;
            }
        if (definition == null || !definition.variants.contains(variant) || !definition.tenantConfigurable)
            throw new IllegalArgumentException("槽位组件或变体不受支持");
        if (object.has("locked") && (!object.get("locked").isBoolean() || object.get("locked").asBoolean() != definition.locked))
            throw new IllegalArgumentException("组件锁定状态不允许修改");
        ObjectNode out = JsonNodeFactory.instance.objectNode().put("component", component).put("variant", variant);
        ObjectNode props = out.putObject("props");
        JsonNode sourceProps = object.get("props");
        if (sourceProps != null) {
            if (!sourceProps.isObject()) throw new IllegalArgumentException("组件 Props 必须是对象");
            java.util.Iterator<String> propsFields = sourceProps.fieldNames();
            while (propsFields.hasNext()) {
                String prop = propsFields.next();
                if (!definition.allowedProps.contains(prop)) throw new IllegalArgumentException("组件 Props 不受支持: " + prop);
                String value = string(sourceProps.get(prop), prop, 160);
                if ("target".equals(prop) && !allowed("help-center", "terms", "privacy").contains(value))
                    throw new IllegalArgumentException("链接目标不受支持");
                props.put(prop, value);
            }
        }
        if (definition.locked) out.put("locked", true);
        return out;
    }

    /**
     * <p>
     * 平台组件定义
     * </p>
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-08-30 01:00:00
     */
    @Getter
    public static final class ComponentDefinition {
        private final String slot;
        private final String component;
        private final List<String> variants;
        private final boolean tenantConfigurable;
        private final boolean locked;
        private final Set<String> allowedProps;

        private ComponentDefinition(String slot, String component, List<String> variants,
                                    boolean tenantConfigurable, boolean locked, Set<String> allowedProps) {
            this.slot = slot;
            this.component = component;
            this.variants = variants;
            this.tenantConfigurable = tenantConfigurable;
            this.locked = locked;
            this.allowedProps = allowedProps;
        }

    }
}
