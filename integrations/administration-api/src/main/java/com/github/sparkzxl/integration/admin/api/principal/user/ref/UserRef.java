package com.github.sparkzxl.integration.admin.api.principal.user.ref;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 企业成员的稳定展示引用，不携带凭据、联系方式或扩展属性。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserRef implements Serializable {
    private static final long serialVersionUID = 1L;
    private Long id;
    private String userCode;
    private String username;
    private String name;
    private String nickname;
    private Boolean status;
}
