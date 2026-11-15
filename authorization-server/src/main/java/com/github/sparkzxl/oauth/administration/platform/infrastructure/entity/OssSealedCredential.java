package com.github.sparkzxl.oauth.administration.platform.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * OSS服务账号密文
 *
 * @author zhouxinlei
 * @see Serializable
 * @since 2026-10-08
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_oss_sealed_credential")
@ApiModel(value = "OssSealedCredential对象", description = "OSS服务账号密文")
public class OssSealedCredential implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("OSS密封凭据引用")
    @TableId(value = "secret_ref", type = IdType.INPUT)
    private String secretRef;

    @ApiModelProperty("密钥环加密凭据")
    @TableField("envelope")
    private String envelope;

    @ApiModelProperty("创建时间（UTC，毫秒）")
    @TableField("created_at")
    private LocalDateTime createdAt;
}
