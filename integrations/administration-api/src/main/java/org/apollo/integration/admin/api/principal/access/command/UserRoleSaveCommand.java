package org.apollo.integration.admin.api.principal.access.command;

import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 用户角色保存命令对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserRoleSaveCommand implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long userId;
    private String socialCreditCode;
    private List<String> roleCodes;
}
