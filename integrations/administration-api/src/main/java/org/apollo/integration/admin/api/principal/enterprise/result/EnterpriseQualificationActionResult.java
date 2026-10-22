package org.apollo.integration.admin.api.principal.enterprise.result;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 原操作成功状态；保留 false 和 null，不将失败转换为成功。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnterpriseQualificationActionResult implements Serializable {
    private static final long serialVersionUID = 1L;
    private Boolean success;

    public static EnterpriseQualificationActionResult of(Boolean value) {
        return new EnterpriseQualificationActionResult(value);
    }
}
