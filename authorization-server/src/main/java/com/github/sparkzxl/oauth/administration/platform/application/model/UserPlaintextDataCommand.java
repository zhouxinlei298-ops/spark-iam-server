package com.github.sparkzxl.oauth.administration.platform.application.model;

import java.io.Serializable;
import java.util.List;
import lombok.Data;

/**
 * 定向单用户明文数据揭示命令。
 *
 * <p>调用方身份与租户均由服务端派生，请求不得携带自报身份字段；fieldCodes 缺省时由
 * 组合服务解析为该用途允许的用户全部已登记保护字段。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-27
 */
@Data
public class UserPlaintextDataCommand implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long userId;
    private List<String> fieldCodes;
    private ProtectedFieldPurpose purpose;
    private String reason;
    private String correlationId;

    /**
     * 返回不包含明文和原始原因的命令摘要。
     *
     * @return 脱敏后的命令摘要
     */
    @Override
    public String toString() {
        return "UserPlaintextDataCommand{userId=" + userId + ", fieldCodes=" + fieldCodes + ", purpose=" + purpose
                + ", correlationId='" + correlationId + "', reason=***}";
    }
}
