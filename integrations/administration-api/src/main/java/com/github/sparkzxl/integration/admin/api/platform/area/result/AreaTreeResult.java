package com.github.sparkzxl.integration.admin.api.platform.area.result;

import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 地区树结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AreaTreeResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String value;
    private String label;
    private String pid;
    private Integer level;
    private Boolean status;
    private List<AreaTreeResult> children;
}
