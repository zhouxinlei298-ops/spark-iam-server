package com.github.sparkzxl.integration.admin.api.principal.user.query;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 企业查询条件。
 *
 * <p>统一社会信用代码和企业名称均为可选字段；只传其中一个时按该字段过滤，
 * 同时传入时要求命中同一条企业记录。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see RBAC0Query
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnterpriseQuery implements Serializable {

    private static final long serialVersionUID = 4625392333792341490L;

    /** 统一社会信用代码，精确匹配。 */
    private String socialCreditCode;

    /** 企业名称，模糊匹配。 */
    private String enterpriseName;
}
