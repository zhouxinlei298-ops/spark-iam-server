package com.github.sparkzxl.oauth.administration.platform.application.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 保护字段揭示审计查询对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProtectedFieldRevealAuditQuery implements Serializable {

    private static final long serialVersionUID = 1L;

    private long current;
    private long size;
    private String tenantId;
    private String gatewayCaller;
    private String requesterCaller;
    private String ownerType;
    private String fieldCode;
    private String purpose;
    private String resultCode;
    private String stage;
    private String correlationId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
}
