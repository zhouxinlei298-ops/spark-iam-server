package com.github.sparkzxl.oauth.administration.principal.domain.model;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Value;
import java.time.*;
import java.math.BigDecimal;
import java.util.Map;

/**
 * 关联查询的独立只读投影；不携带持久化行为或用户凭据。
 *
 * <p>customData 构造与读取均做深拷贝（原实现经 fastjson 序列化往返，
 * 057 迁移后改 Jackson {@code convertValue} 等价实现），保证外部对嵌套结构的
 * 修改不穿透到快照内部状态。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Value
public class StationMembershipSnapshot {

    /** customData 深拷贝专用：convertValue 序列化往返产生全新 Map/List 树 */
    private static final ObjectMapper COPY_MAPPER = new ObjectMapper();

    Long id;
    String code;
    String name;
    String describe;
    Boolean status;
    String statusName;
    Long createdBy;
    LocalDateTime createdAt;
    Long updatedBy;
    LocalDateTime updatedAt;
    Map<String, Object> customData;
    public StationMembershipSnapshot(Long id, String code, String name, String describe, Boolean status, String statusName, Long createdBy, LocalDateTime createdAt, Long updatedBy, LocalDateTime updatedAt, Map<String, Object> customData) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.describe = describe;
        this.status = status;
        this.statusName = statusName;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        this.updatedBy = updatedBy;
        this.updatedAt = updatedAt;
        this.customData = deepCopy(customData);
    }
    public Map<String, Object> getCustomData() { return deepCopy(customData); }

    private static Map<String, Object> deepCopy(Map<String, Object> source) {
        if (source == null) {
            return null;
        }
        return COPY_MAPPER.convertValue(source, new TypeReference<Map<String, Object>>() { });
    }
}
