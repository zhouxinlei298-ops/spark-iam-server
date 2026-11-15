package com.github.sparkzxl.oauth.administration.principal.domain.model;

import lombok.Value;
import java.time.*;
import java.math.BigDecimal;
import com.alibaba.fastjson.JSONObject;

/**
 * 关联查询的独立只读投影；不携带持久化行为或用户凭据。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Value
public class EnterpriseMembershipSnapshot {
    Long id;
    String socialCreditCode;
    String enterpriseName;
    String enterpriseType;
    String enterpriseTypeName;
    String enterpriseTags;
    String enterpriseTagsName;
    String mainRoles;
    String unitProperty;
    String unitCategory;
    String industryType;
    String officeAddress;
    String provinceCode;
    String provinceName;
    String cityCode;
    String cityName;
    String areaCode;
    String areaName;
    String registerAddress;
    String legalPersonName;
    String legalPersonIdNumber;
    String legalPersonPhone;
    String contactName;
    String contactPhone;
    String contactEmail;
    String contactAddress;
    BigDecimal registeredCapital;
    LocalDate establishDate;
    String enterpriseBusinessScope;
    String enterpriseIntroduction;
    LocalDate businessLicenseStartDate;
    LocalDate businessLicenseEndDate;
    String businessLicenseFile;
    Integer registerSource;
    String registerSourceName;
    Integer integrityScore;
    BigDecimal totalScore;
    Boolean status;
    String statusName;
    Long createdBy;
    LocalDateTime createdAt;
    Long updatedBy;
    LocalDateTime updatedAt;
}
