package org.apollo.integration.admin.api.principal.enterprise.result;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 企业结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnterpriseResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String socialCreditCode;
    private String enterpriseName;
    private String enterpriseType;
    private String enterpriseTypeName;
    private String enterpriseTags;
    private String enterpriseTagsName;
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
    private String registerAreaName;
    private String registerAddress;
    private String legalPersonName;
    private String legalPersonIdNumber;
    /**
     * 法定代表人证件号掩码值；仅用于普通安全读取。
     */
    private String legalPersonIdNumberMasked;
    private String legalPersonPhone;
    /**
     * 法定代表人手机号掩码值；仅用于普通安全读取。
     */
    private String legalPersonPhoneMasked;
    private String contactName;
    private String contactPhone;
    /**
     * 联系人手机号掩码值；仅用于普通安全读取。
     */
    private String contactPhoneMasked;
    private String contactEmail;
    /**
     * 联系人邮箱掩码值；仅用于普通安全读取。
     */
    private String contactEmailMasked;
    private String contactAddress;
    private BigDecimal registeredCapital;
    private LocalDate establishDate;
    private String enterpriseBusinessScope;
    private String enterpriseIntroduction;
    private LocalDate businessLicenseStartDate;
    private LocalDate businessLicenseEndDate;
    private String businessLicenseFile;
    private Integer registerSource;
    private String registerSourceName;
    private Integer integrityScore;
    private BigDecimal totalScore;
    private Boolean status;
    private String statusName;
    private Long createdBy;
    private LocalDateTime createdAt;
    private Long updatedBy;
    private LocalDateTime updatedAt;
    private String hmac;
}
