package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.*;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleVO;

/**
 * <p>
 * 组织机构对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "OrganizationData", description = "组织机构对象")
public class OrganizationData implements Serializable {

    private static final long serialVersionUID = 1434250679988786785L;
    @ApiModelProperty(value = "组织机构ID")
    private String id;

    @ApiModelProperty(value = "组织机构类型")
    private String type;

    @ApiModelProperty(value = "组织机构类型名称")
    private String typeName;

    @ApiModelProperty(value = "组织机构名称")
    private String name;

    @ApiModelProperty("岗位列表")
    private List<StationVO> stationList;

    @ApiModelProperty("角色列表")
    private List<RoleVO> roleList;
}
