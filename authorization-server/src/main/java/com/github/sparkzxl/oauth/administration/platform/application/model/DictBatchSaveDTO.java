package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import javax.validation.Valid;
import javax.validation.constraints.NotEmpty;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 字典项批量保存对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-05
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "DictBatchSaveDTO", description = "字典项批量保存对象")
public class DictBatchSaveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "字典类别")
    @NotEmpty(message = "字典类别不能为空")
    private String dataType;

    @ApiModelProperty(value = "字典项列表")
    @NotEmpty(message = "字典项列表不能为空")
    @Valid
    private List<DictSaveDTO> dictList;
}
