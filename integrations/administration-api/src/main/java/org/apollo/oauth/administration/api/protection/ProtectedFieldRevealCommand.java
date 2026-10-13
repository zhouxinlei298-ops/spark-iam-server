package org.apollo.oauth.administration.api.protection;

import java.io.Serializable;
import java.util.List;
import lombok.Data;

/**
 * 受控批量明文揭示命令。
 *
 * <p>只有 auth-server 门面可以填充 tenantId、gatewayCaller 和 requesterCaller，
 * 对外 SDK 请求不得接收这些字段。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
public class ProtectedFieldRevealCommand implements Serializable {
    private static final long serialVersionUID = 1L;

    private String tenantId;
    private String gatewayCaller;
    private String requesterCaller;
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
        return "ProtectedFieldRevealCommand{tenantId='" + tenantId + "', gatewayCaller='" + gatewayCaller
                + "', requesterCaller='" + requesterCaller + "', ownerType='" + ownerType + "', ownerCount="
                + (ownerIds == null ? 0 : ownerIds.size()) + ", fieldCodes=" + fieldCodes + ", purpose=" + purpose
                + ", correlationId='" + correlationId + "', reason=***}";
    }
}
