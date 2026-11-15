package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 用户岗位绑定DTO对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-30
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "UserStationDTO", description = "用户岗位绑定DTO对象")
public class UserStationDTO implements Serializable {

    private static final long serialVersionUID = -5633482775522832443L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "用户ID", example = "1")
    private Long userId;

    @ApiModelProperty(value = "岗位ID", example = "1")
    private Long stationId;


}
