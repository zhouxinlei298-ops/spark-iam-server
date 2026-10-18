package org.apollo.integration.admin.api.principal.enterprise.command;

import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 企业主体更新命令对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnterpriseSubjectUpdateCommand implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String socialCreditCode;
    private String enterpriseName;
    private String openBankAccount;
    private String openBankAccountName;
    private String openBankName;
    private String scanFile;
    private LocalDateTime updatedAt;
    private Long updatedBy;
}
