package com.github.sparkzxl.integration.admin.api.platform.dictionary.result;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Dictionary条目结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DictionaryEntryResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String dataType;
    private String dataTypeName;
    private String dataCode;
    private String dataName;
    private String dataValue;
    private String remark;
    private Integer sort;
    private Integer state;
}
