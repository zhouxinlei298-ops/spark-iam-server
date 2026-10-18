package org.apollo.integration.admin.api.principal.onboarding.command;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 企业初始化数据；仅供企业与用户关联的一次性 onboarding 事务使用。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnterpriseInitializationCommand implements Serializable {

    private static final long serialVersionUID = 1L;

    private String socialCreditCode;
    private String enterpriseName;
    private String enterpriseType;
    private String enterpriseTags;
    private String mainRoles;
    private String unitProperty;
    private String unitCategory;
    private String industryType;
    private String officeAddress;
    private String provinceCode;
    private String provinceName;
    private String cityCode;
    private String cityName;
    private String areaCode;
    private String areaName;
    private String registerAddress;
    private String legalPersonName;
    private String legalPersonIdNumber;
    private String legalPersonPhone;
    private String contactName;
    private String contactPhone;
    private String contactEmail;
    private String contactAddress;
    private BigDecimal registeredCapital;
    private LocalDate establishDate;
    private String enterpriseBusinessScope;
    private String enterpriseIntroduction;
    private LocalDate businessLicenseStartDate;
    private LocalDate businessLicenseEndDate;
    private String businessLicenseFile;
    private Integer registerSource;
    private Integer integrityScore;
    private BigDecimal totalScore;
    private String hmac;
}
