package com.github.sparkzxl.oauth.iam.authorization.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * Scope 展示视图，用于授权同意页渲染 scope 的名称与描述。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "ScopeVO", description = "授权作用域展示信息")
public class ScopeVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("scope 编码")
    private String code;

    @ApiModelProperty("scope 名称")
    private String name;

    @ApiModelProperty("scope 描述")
    private String description;

    /**
     * ScopeVO构造器。
     *
     */
    public ScopeVO() {
    }

    /**
     * ScopeVO构造器。
     *
     * @param code        编码参数
     * @param name        名称参数
     * @param description description参数
     */
    public ScopeVO(String code, String name, String description) {
        this.code = code;
        this.name = name;
        this.description = description;
    }
}
