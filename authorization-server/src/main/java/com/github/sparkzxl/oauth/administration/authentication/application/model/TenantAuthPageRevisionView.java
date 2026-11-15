package com.github.sparkzxl.oauth.administration.authentication.application.model;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 租户认证页品牌版本视图
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-30 01:00:00
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "TenantAuthPageRevisionView", description = "租户认证页品牌版本视图")
public class TenantAuthPageRevisionView implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("发布版本")
    private Integer version;

    @ApiModelProperty("配置 Schema 版本")
    private String schemaVersion;

    @ApiModelProperty("发布快照")
    private JsonNode snapshot;

    @ApiModelProperty("发布人")
    private Long publishedBy;

    @ApiModelProperty("发布时间")
    private LocalDateTime publishedAt;
}
