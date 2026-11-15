package com.github.sparkzxl.oauth.administration.authentication.application.model;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 租户认证页品牌配置管理视图
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-30 01:00:00
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "TenantAuthPageProfileView", description = "租户认证页品牌配置管理视图")
public class TenantAuthPageProfileView implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("配置 Schema 版本")
    private String schemaVersion;

    @ApiModelProperty("状态：DRAFT/PUBLISHED/DISABLED")
    private String status;

    @ApiModelProperty("草稿配置")
    private JsonNode draft;

    @ApiModelProperty("当前发布版本")
    private Integer publishedVersion;

    @ApiModelProperty("乐观锁版本")
    private Integer version;
}
