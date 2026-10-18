package org.apollo.integration.admin.api.principal.enterprise.command;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 企业资质更新命令对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnterpriseQualificationUpdateCommand implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String socialCreditCode;
    private String enterpriseName;
    private String qualificationType;
    private String qualificationName;
    private String qualificationCode;
    private LocalDate qualificationEndTime;
    private String qualificationImg;
    private LocalDateTime updatedAt;
    private Long updatedBy;
}
