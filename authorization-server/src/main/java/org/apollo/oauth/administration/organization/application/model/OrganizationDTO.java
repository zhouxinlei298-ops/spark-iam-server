package org.apollo.oauth.administration.organization.application.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateSerializer;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;
import lombok.*;
import lombok.experimental.Accessors;
import org.apollo.oauth.administration.shared.domain.model.dto.CustomDTO;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * <p>
 * 组织DTO对象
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
@ApiModel(value = "OrganizationDTO", description = "组织DTO对象")
public class OrganizationDTO extends CustomDTO<Long> implements Serializable {

    private static final long serialVersionUID = 37231130413953561L;
    @ApiModelProperty(value = "组织ID列表", example = "1")
    private List<Long> idList;

    @ApiModelProperty(value = "组织类型")
    private String organizationType;

    @ApiModelProperty(value = "组织类型列表")
    private List<String> organizationTypeList;

    @ApiModelProperty(value = "名称")
    private String label;

    @ApiModelProperty(value = "parentId", example = "1")
    private Long parentId;

    @ApiModelProperty(value = "父级组织ID列表", example = "1")
    private List<Long> parentIdList;

    @ApiModelProperty("父组织名称")
    private String parentName;

    @ApiModelProperty(value = "状态 0禁用,1启用")
    private Boolean status;

    @ApiModelProperty(value = "递归层级深度:0不递归")
    private Integer deepPath;

    @ApiModelProperty(value = "指定查询日期")
    @JsonDeserialize(using = LocalDateDeserializer.class)
    @JsonSerialize(using = LocalDateSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd", timezone = "GMT+8")
    private LocalDate queryDate;

    @ApiModelProperty(value = "是否查询RBAC权限模型")
    private Boolean rbacEnabled;

    @ApiModelProperty(value = "排除组织范围绑定请求:排除关联过组织范围数据")
    private OrganizationScopeDTO notContainScope;

}
