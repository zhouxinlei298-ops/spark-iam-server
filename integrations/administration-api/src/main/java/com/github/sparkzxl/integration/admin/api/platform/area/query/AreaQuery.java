package com.github.sparkzxl.integration.admin.api.platform.area.query;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 地区查询对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AreaQuery implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 地区层级（例如省=1、市=2、区=3）。
     */
    private Integer level;
    /**
     * 状态
     */
    private Boolean status;
    /**
     * 父级ID
     */
    private String parentId;
}
