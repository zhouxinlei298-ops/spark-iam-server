package com.github.sparkzxl.integration.admin.api.platform.protection.result;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 保护字段揭示审计结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProtectedFieldRevealAuditResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String tenantId;
    private String gatewayCaller;
    private String requesterCaller;
    private String ownerType;
    private Integer ownerCount;
    private List<String> fieldCodes;
    private String purpose;
    private String reasonHash;
    private String correlationId;
    private String resultCode;
    private String stage;
    private LocalDateTime createdAt;
}
