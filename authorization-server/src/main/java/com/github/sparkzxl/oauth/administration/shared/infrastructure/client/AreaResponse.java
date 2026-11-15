package com.github.sparkzxl.oauth.administration.shared.infrastructure.client;

import com.baomidou.mybatisplus.annotation.TableField;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.Serializable;
import java.util.List;
import lombok.*;

/**
 * 地区实体类
 *
 * @author zhouxinlei
 * @since 2021-10-14 16:29:23
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@ToString
@Builder(toBuilder = true)
public class AreaResponse implements Serializable {

    private static final long serialVersionUID = 4074165708787948805L;

    /**
     * 区域编码  街道没有独有的adCode，均继承父类（区县）的adCode
     */
    @JsonProperty(value = "adcode")
    private Long code;

    /**
     * 父级id
     */
    @JsonProperty(value = "parent_code")
    private Long parentCode;

    /**
     * 名称
     */
    @JsonProperty(value = "name")
    private String name;

    /**
     * 等级  国家 省 市 区/县
     */
    @JsonProperty(value = "level")
    private String level;


    /**
     * 经度，纬度
     */
    @JsonProperty(value = "center")
    private String center;

    /**
     * 子节点
     */
    @TableField(exist = false)
    private List<AreaResponse> districts;

    @TableField(exist = false)
    private List<AreaResponse> childrenList;
}
