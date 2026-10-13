package org.apollo.oauth.administration.shared.domain.constant.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 企业认证状态
 *
 * @author zhouxinlei
 * @since 2024-03-08 08:51:12
 */
@AllArgsConstructor
@Getter
public enum EnterpriseAuthStateEnum {
    PENDING(0, "待认证"),
    IN_PROCESS(1, "认证中"),
    PASS(2, "通过"),
    REJECT(3, "不通过");
    private final Integer state;
    private final String desc;

    public static EnterpriseAuthStateEnum get(Integer state) {
        for (EnterpriseAuthStateEnum value : values()) {
            if (value.getState().equals(state)) {
                return value;
            }
        }
        return null;
    }
}
