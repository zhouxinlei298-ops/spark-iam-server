package org.apollo.oauth.administration.shared.domain.constant.enums;

import java.util.Objects;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * description：模板类型枚举类
 *
 * @author charles.zhou
 * @since 2020/6/7 3:28 下午
 */
@Getter
@AllArgsConstructor
public enum TemplateTypeEnum {

    /**
     * 模板类型
     */
    USER("user", "用户"),
    ROLE("role", "角色"),
    MENU("menu", "菜单"),
    STATION("station", "岗位"),
    ORGANIZATION("organization", "组织");

    final String code;

    final String desc;

    public static String getValue(String code) {
        for (TemplateTypeEnum ele : values()) {
            if (Objects.equals(ele.getCode(), code)) {
                return ele.getDesc();
            }
        }
        return null;
    }

    public static TemplateTypeEnum getEnum(String code) {
        for (TemplateTypeEnum ele : values()) {
            if (Objects.equals(ele.getCode(), code)) {
                return ele;
            }
        }
        return null;
    }

}
