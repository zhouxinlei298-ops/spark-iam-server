package com.github.sparkzxl.oauth.administration.principal.domain.query;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * principal 内部企业查询条件。
 *
 * <p>统一社会信用代码和企业名称均为可选字段；同时存在时要求命中同一条企业记录。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see Rbac0Criteria
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RbacEnterpriseCriteria {

    /** 统一社会信用代码，精确匹配。 */
    private String socialCreditCode;

    /** 企业名称，模糊匹配。 */
    private String enterpriseName;
}
