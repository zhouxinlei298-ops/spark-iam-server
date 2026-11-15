package com.github.sparkzxl.integration.admin.api.principal.user.command;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 变更密码命令对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChangePasswordCommand implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String originalPassword;
    private String password;
}
