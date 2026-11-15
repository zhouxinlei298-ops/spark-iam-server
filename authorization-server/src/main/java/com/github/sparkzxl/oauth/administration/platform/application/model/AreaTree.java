package com.github.sparkzxl.oauth.administration.platform.application.model;

import com.github.sparkzxl.core.tree.TreeNode;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.ObjectUtils;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.AreaLevelEnum;

/**
 * 地区node
 *
 * @author zhouxinlei
 * @since 2021-10-15 09:00:24
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AreaTree extends TreeNode<AreaTree, Long> {

    private static final long serialVersionUID = 3021640837697385815L;
    @ApiModelProperty(value = "行政区划级别 0:国家 1:省份/直辖市 2:地市 3:区/县 4:街道/乡镇 5:村")
    protected Integer level;

    @ApiModelProperty(value = "行政区划级别 0:国家 1:省份/直辖市 2:地市 3:区/县 4:街道/乡镇 5:村")
    protected String levelName;

    @ApiModelProperty("标准行政区划编码(12位)")
    private String universalStandardCode;

    @ApiModelProperty("是否过期（0：未过期，1：已过期）")
    private Integer isExpire;

    @ApiModelProperty("是否过期名称")
    private String isExpireName;

    @ApiModelProperty("是否自定义（0：国标，1：自定义）")
    private Integer isCustom;

    @ApiModelProperty("是否自定义名称")
    private String isCustomName;

    /**
     * 获取IsCustom名称。
     *
     * @return 字符串结果
     */
    public String getIsCustomName() {
        return isCustom != null && isCustom == 1 ? "自定义" : "国标";
    }

    /**
     * 获取Is过期名称。
     *
     * @return 字符串结果
     */
    public String getIsExpireName() {
        return isExpire != null && isExpire == 1 ? "已过期" : "未过期";
    }

    /**
     * 获取Level名称。
     *
     * @return 字符串结果
     */
    public String getLevelName() {
        AreaLevelEnum areaLevelEnum = AreaLevelEnum.get(level);
        if (ObjectUtils.isNotEmpty(areaLevelEnum)) {
            return areaLevelEnum.getDesc();
        }
        return null;
    }
}
