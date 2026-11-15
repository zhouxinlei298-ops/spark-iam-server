package com.github.sparkzxl.oauth.iam.authorization.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 授权交互结果展示对象。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "AuthorizationInteractionResultVO", description = "统一授权交互处理结果")
public class AuthorizationInteractionResultVO implements Serializable {

    private static final long serialVersionUID = -4648381335555129443L;

    @ApiModelProperty("服务端生成的下一跳地址")
    private String location;
}
