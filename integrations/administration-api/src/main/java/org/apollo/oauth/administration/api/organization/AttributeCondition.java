package org.apollo.oauth.administration.api.organization;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 属性条件。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AttributeCondition implements Serializable {

    private static final long serialVersionUID = 1L;

    private String fieldCode;
    private String dataType;
    private Integer condition;
    private String actualValue;
    private String dataKey;
}
