package com.github.sparkzxl.oauth.administration.shared.domain.model.attribute;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * <p>
 * 扩展属性主体类型
 * </p>
 *
 * <p>扩展属性的挂载主体由服务端封闭枚举，每种主体类型对应一类属性处理器与一张
 * {@code sys_*_attribute} 存储表；{@code sys_template.template_code} 不是可自由命名的资源标识，
 * 新增/修改模板时必须取值于本枚举，避免产生无处理器可路由的死模板。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-24
 */
@Getter
public enum AttributeSubjectType {

    /**
     * 用户
     */
    USER("user", "用户"),

    /**
     * 角色
     */
    ROLE("role", "角色"),

    /**
     * 组织
     */
    ORGANIZATION("organization", "组织"),

    /**
     * 菜单
     */
    MENU("menu", "菜单"),

    /**
     * 岗位
     */
    STATION("station", "岗位");

    /**
     * 主体类型编码。
     *
     */
    private final String code;

    /**
     * 主体类型中文名称。
     *
     */
    private final String name;

    /**
     * AttributeSubjectType构造器。
     *
     * @param code 主体类型编码，与属性处理器 templateCode 及 sys_template.template_code 一致
     * @param name 主体类型中文名称
     */
    AttributeSubjectType(String code, String name) {
        this.code = code;
        this.name = name;
    }

    /**
     * 按编码解析主体类型。
     *
     * @param code 编码参数，忽略大小写
     * @return 匹配的主体类型，无匹配时为 null
     */
    public static AttributeSubjectType fromCode(String code) {
        if (StringUtils.isBlank(code)) {
            return null;
        }
        String normalized = code.toLowerCase(Locale.ROOT);
        for (AttributeSubjectType subjectType : values()) {
            if (subjectType.code.equals(normalized)) {
                return subjectType;
            }
        }
        return null;
    }

    /**
     * 拼接全部主体类型编码，用于错误提示。
     *
     * @return 编码提示结果
     */
    public static String joinedCodes() {
        return Arrays.stream(values())
                .map(AttributeSubjectType::getCode)
                .collect(Collectors.joining("、"));
    }
}
