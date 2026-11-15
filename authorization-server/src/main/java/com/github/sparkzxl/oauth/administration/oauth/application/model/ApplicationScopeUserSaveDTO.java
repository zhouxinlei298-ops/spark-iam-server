package com.github.sparkzxl.oauth.administration.oauth.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 应用授权用户保存对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-03-27
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "ApplicationScopeUserSaveDTO", description = "应用授权用户保存对象")
public class ApplicationScopeUserSaveDTO implements Serializable {

    private static final long serialVersionUID = 7805959045248340592L;
    @ApiModelProperty(value = "应用ID")
    @NotEmpty(message = "应用ID不能为空")
    private String appId;

    @ApiModelProperty(value = "用户ID", example = "1")
    @NotNull(message = "用户不能为空")
    private List<Long> userIdList;

}
