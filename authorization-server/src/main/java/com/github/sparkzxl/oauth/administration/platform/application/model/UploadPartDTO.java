package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 服务端接片请求参数（来自接片 URL 的查询串：session/part/expires/sig）。
 *
 * <p>本 DTO 只承载查询串参数，请求体为原始分片字节；签名与时效校验、分片编号与
 * 字节数校验全部在应用/领域层完成，保持接片失败矩阵（400/403/404/409）稳定。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-13
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "UploadPartDTO", description = "服务端接片请求参数")
public class UploadPartDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("服务端上传会话标识（32 位十六进制）")
    private String session;

    @ApiModelProperty("分片编号，从 1 开始")
    private Integer part;

    @ApiModelProperty("票据过期时间戳（epoch 毫秒）")
    private Long expires;

    @ApiModelProperty("接片票据签名")
    private String sig;
}
