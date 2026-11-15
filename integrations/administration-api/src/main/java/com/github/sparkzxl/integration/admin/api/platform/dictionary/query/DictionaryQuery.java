package com.github.sparkzxl.integration.admin.api.platform.dictionary.query;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Dictionary查询对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DictionaryQuery implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 数据类型
     */
    private String dataType;
}
