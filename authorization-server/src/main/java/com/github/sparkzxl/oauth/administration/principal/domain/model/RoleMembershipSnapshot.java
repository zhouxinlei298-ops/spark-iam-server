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
public class RoleMembershipSnapshot {
    Long id;
    String type;
    String typeName;
    String code;
    String name;
    String describe;
    Boolean status;
    String statusName;
    Boolean editStatus;
    Long createdBy;
    LocalDateTime createdAt;
    Long updatedBy;
    LocalDateTime updatedAt;
    JSONObject customData;
    public RoleMembershipSnapshot(Long id, String type, String typeName, String code, String name, String describe, Boolean status, String statusName, Boolean editStatus, Long createdBy, LocalDateTime createdAt, Long updatedBy, LocalDateTime updatedAt, JSONObject customData) {
        this.id = id;
        this.type = type;
        this.typeName = typeName;
        this.code = code;
        this.name = name;
        this.describe = describe;
        this.status = status;
        this.statusName = statusName;
        this.editStatus = editStatus;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        this.updatedBy = updatedBy;
        this.updatedAt = updatedAt;
        this.customData = customData == null ? null : JSONObject.parseObject(customData.toJSONString());
    }
    public JSONObject getCustomData() { return customData == null ? null : JSONObject.parseObject(customData.toJSONString()); }
}
