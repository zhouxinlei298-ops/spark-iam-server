package com.github.sparkzxl.oauth.administration.shared.domain.model.common;

import com.github.sparkzxl.core.tree.TreeNode;
import java.io.Serializable;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 地区实体类
 *
 * @author zhouxinlei
 * @since 2021-10-14 16:29:23
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AreaModel extends TreeNode<AreaModel, String> implements Serializable {

    private static final long serialVersionUID = -7413372232110506209L;
    /**
     * 12位行政区域码
     */
    private String universalStandardCode;

    /**
     * 等级  国家 省 市 区/县
     */
    private String level;

    /**
     * 经度，纬度
     */
    private String center;
}
