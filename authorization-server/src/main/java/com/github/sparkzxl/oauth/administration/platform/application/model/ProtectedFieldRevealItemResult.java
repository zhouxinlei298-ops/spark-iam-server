package com.github.sparkzxl.oauth.administration.platform.application.model;

import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealErrorCode;

import java.io.Serializable;
import lombok.Builder;
import lombok.Data;

/**
 * 单个主体和受保护字段的揭示结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
public class ProtectedFieldRevealItemResult implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long ownerId;
    private String fieldCode;
    private String value;
    private ProtectedFieldRevealErrorCode errorCode;

    /**
     * 返回不包含明文的结果摘要。
     *
     * @return 脱敏后的结果摘要
     */
    @Override
    public String toString() {
        return "ProtectedFieldRevealItemResult{ownerId=" + ownerId + ", fieldCode='" + fieldCode
                + "', errorCode=" + errorCode + ", value=***}";
    }
}
