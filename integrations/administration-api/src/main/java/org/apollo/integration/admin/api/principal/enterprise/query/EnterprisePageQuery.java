package org.apollo.integration.admin.api.principal.enterprise.query;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 企业分页查询对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnterprisePageQuery implements Serializable {

    private static final long serialVersionUID = 1L;

    private long current;
    private long size;
    private Long id;
    private String socialCreditCode;
    private List<String> socialCreditCodeList;
    private String enterpriseName;
    private String enterpriseType;
    private String enterpriseTypeName;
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
    private Integer integrityScoreStart;
    private Integer integrityScoreEnd;
    private LocalDate queryDate;
}
