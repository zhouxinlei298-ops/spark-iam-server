package org.apollo.integration.admin.api.principal.enterprise.result;

import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 企业CA结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnterpriseCaResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String tenantId;
    private String socialCreditCode;
    private String enterpriseName;
    private String caSupplier;
    private String caSupplierName;
    private String caUkeySn;
    private LocalDateTime bindTime;
    private Long bindUserId;
    private String bindUserAccount;
    private String bindUserName;
    private String channelId;
    private String caIssuer;
    private LocalDateTime effectiveTime;
    private LocalDateTime expirationTime;
    private String caOriginalData;
    private Boolean status;
    private LocalDateTime createdAt;
    private Long createdBy;
    private LocalDateTime updatedAt;
    private Long updatedBy;
}
