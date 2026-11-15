package com.github.sparkzxl.integration.admin.api.principal.user.command;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Forgot密码命令对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ForgotPasswordCommand implements Serializable {

    private static final long serialVersionUID = 1L;

    private String phoneNumber;
    private String verificationCode;
    private String password;
}
