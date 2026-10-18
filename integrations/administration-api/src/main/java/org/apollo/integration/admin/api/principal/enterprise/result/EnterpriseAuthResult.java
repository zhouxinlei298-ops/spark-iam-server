package org.apollo.integration.admin.api.principal.enterprise.result;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 企业认证结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnterpriseAuthResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String socialCreditCode;
    private String enterpriseName;
    private String enterpriseType;
    private String enterpriseTypeName;
    private Integer authType;
    private String authTypeName;
    private String provinceCode;
    private String provinceCodeName;
    private String cityCode;
    private String cityCodeName;
    private String areaCode;
    private String areaCodeName;
    private String registerAddress;
    private String legalPersonName;
    private LocalDate establishDate;
    private String businessLicenseFile;
    private String agentAuthorizationFile;
    private String applyUserName;
    private String applyUserPhone;
    private Long userId;
    private String username;
    private String name;
    private Boolean applyPass;
    private Integer applyResult;
    private String applyResultName;
    private String applyFailReason;
    private LocalDateTime passTime;
    private LocalDateTime createdAt;
    private Long createdBy;
    private LocalDateTime updatedAt;
    private Long updatedBy;
}
