package com.github.sparkzxl.oauth.administration.platform.application.model;

import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldPurpose;

import java.io.Serializable;
import java.util.List;
import lombok.Data;

/**
 * 受控批量明文揭示命令。
 *
 * <p>调用方身份与租户均由服务端派生：调用方取传输层派生的已登记应用名，租户取服务端请求上下文；
 * 请求不得携带租户或网关/请求方标识一类由调用方自报的身份字段。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
public class ProtectedFieldRevealCommand implements Serializable {
    private static final long serialVersionUID = 1L;

    private String ownerType;
    private List<Long> ownerIds;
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
        return "ProtectedFieldRevealCommand{ownerType='" + ownerType + "', ownerCount="
                + (ownerIds == null ? 0 : ownerIds.size()) + ", fieldCodes=" + fieldCodes + ", purpose=" + purpose
                + ", correlationId='" + correlationId + "', reason=***}";
    }
}
