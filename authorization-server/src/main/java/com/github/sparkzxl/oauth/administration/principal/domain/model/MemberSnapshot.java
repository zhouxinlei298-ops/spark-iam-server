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
public class MemberSnapshot {
    Long id;
    String userCode;
    String tenantId;
    String userType;
    String userTypeName;
    String rbacModel;
    String rbacModelName;
    String username;
    String name;
    String nickname;
    String email;
    Boolean emailVerified;
    String birthdate;
    String gender;
    String phoneNumber;
    Boolean phoneNumberVerified;
    String address;
    String avatar;
    Integer positionStatus;
    String positionStatusName;
    Boolean status;
    String statusName;
    Long createdBy;
    LocalDateTime createdAt;
    Long updatedBy;
    LocalDateTime updatedAt;
    Long organizationId;
}
