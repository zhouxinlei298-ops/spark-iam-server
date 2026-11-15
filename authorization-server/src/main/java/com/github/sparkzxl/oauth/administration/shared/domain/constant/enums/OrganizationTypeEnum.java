package com.github.sparkzxl.oauth.administration.shared.domain.constant.enums;

import java.util.Objects;
import lombok.Getter;

/**
 * 机构类型
 *
 * @author zhouxinlei
 * @since 2023-08-29 10:45:43
 */
@Getter
public enum OrganizationTypeEnum {

    PROPRIETOR_UNIT("proprietor_unit", "业主单位"),
    PROPRIETOR_MANAGE_UNIT("proprietor_manage_unit", "业主管理部门"),
    SUPERVISION_ORGANIZATION("supervision_organization", "纪委监察单位"),
    INDUSTRY_COMPETENT_UNIT("industry_competent_unit", "行业主管单位"),
    TRADING_CENTER("trading_center", "交易监管单位"),
    CONTRACTING_NATURAL_PERSON("contracting_natural_person", "自然人"),
    ENTERPRISE("enterprise", "企业"),
    ENGINEERING_PERSONNEL("engineering_personnel", "工程人员"),
    ;

    private final String code;
    private final String name;

    OrganizationTypeEnum(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public static OrganizationTypeEnum getByCode(String code) {
        OrganizationTypeEnum[] values = values();
        for (OrganizationTypeEnum value : values) {
            if (Objects.equals(value.code, code)) {
                return value;
            }
        }
        return null;
    }

}
