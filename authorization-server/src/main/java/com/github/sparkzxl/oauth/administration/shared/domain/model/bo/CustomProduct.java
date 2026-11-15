package com.github.sparkzxl.oauth.administration.shared.domain.model.bo;

import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Data;

/**
 * 自定义产品
 *
 * @author zhouxinlei
 * @since 2023-05-03 11:30:16
 */
@Data
public class CustomProduct implements Serializable {

    private static final long serialVersionUID = 3375070086051750417L;
    @ApiModelProperty("字段列表")
    List<CustomProductField> fieldList;
    @ApiModelProperty("模板id")
    private String templateId;
    @ApiModelProperty("模板code")
    private String templateCode;
    @ApiModelProperty("模板名称")
    private String templateName;

}
