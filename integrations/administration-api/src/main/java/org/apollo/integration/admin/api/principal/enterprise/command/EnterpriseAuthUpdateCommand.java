package org.apollo.integration.admin.api.principal.enterprise.command;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 企业认证更新命令对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnterpriseAuthUpdateCommand implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String socialCreditCode;
    private String enterpriseName;
    private String enterpriseType;
    private Integer authType;
    private String provinceCode;
    private String cityCode;
    private String areaCode;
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
    private String applyFailReason;
    private LocalDateTime passTime;
}
