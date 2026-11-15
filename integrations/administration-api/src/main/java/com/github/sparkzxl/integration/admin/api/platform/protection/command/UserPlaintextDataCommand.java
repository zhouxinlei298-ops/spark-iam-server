package com.github.sparkzxl.integration.admin.api.platform.protection.command;

import com.github.sparkzxl.integration.admin.api.platform.protection.ProtectedFieldPurpose;

import java.io.Serializable;
import java.util.List;
import lombok.Data;

/**
 * 定向单用户明文数据揭示命令。
 *
 * <p>调用方身份与租户均由服务端派生：调用方取传输层派生的已登记应用名，租户取服务端请求上下文；
 * 请求不得携带租户或网关/请求方标识一类由调用方自报的身份字段。fieldCodes 缺省时由服务端解析为
 * 该用途允许的用户全部已登记保护字段。</p>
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
