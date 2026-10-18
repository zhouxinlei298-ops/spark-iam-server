package org.apollo.integration.admin.api.principal.enterprise.command;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 企业及资质保存命令对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnterpriseAndQualificationSaveCommand implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String socialCreditCode;
    private String enterpriseName;
    private String officeAddress;
    private String provinceCode;
    private String provinceName;
    private String cityCode;
    private String cityName;
    private String areaCode;
    private String areaName;
    private String qualificationCollection;
    private String registerAddress;
    private String registerAreaName;
    private String legalPersonName;
    private String legalPersonIdNumber;
    private String legalPersonPhone;
    private String contactName;
    private String contactPhone;
    private String contactEmail;
    private BigDecimal registeredCapital;
    private LocalDate establishDate;
    private LocalDate businessLicenseStartDate;
    private LocalDate businessLicenseEndDate;
    private String businessLicense;
    private String enterpriseBusinessScope;
    private String enterpriseIntroduction;
    private Integer enterpriseRansactionType;
    private Integer registerSource;
    private String enterpriseIntegerroduction;
    private String enterpriseQualificationArray;
    private String mainRoles;
    private String unitProperty;
    private String unitCategory;
    private String contactAddress;
    private String businessLicenseFile;
}
