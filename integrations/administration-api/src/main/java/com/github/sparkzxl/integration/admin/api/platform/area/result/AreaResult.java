package com.github.sparkzxl.integration.admin.api.platform.area.result;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 地区结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AreaResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String value;
    private String label;
    private String pid;
    private Integer level;
    private String universalStandardCode;
    private Integer sort;
    private Boolean status;
}
