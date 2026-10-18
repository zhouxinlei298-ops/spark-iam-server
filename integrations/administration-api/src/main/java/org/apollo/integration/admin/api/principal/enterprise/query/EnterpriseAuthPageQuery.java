package org.apollo.integration.admin.api.principal.enterprise.query;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 企业认证分页查询对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnterpriseAuthPageQuery implements Serializable {

    private static final long serialVersionUID = 1L;

    private long current;
    private long size;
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
    private String applyUserName;
    private String applyUserPhone;
    private Long userId;
    private String username;
    private String name;
    private Boolean applyPass;
    private Integer applyResult;
    private String applyFailReason;
    private LocalDateTime passTime;
    private LocalDateTime updatedAt;
    private Long updatedBy;
}
