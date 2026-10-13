package org.apollo.oauth.administration.api.enterprise;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 企业用户注册命令对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnterpriseUserRegisterCommand implements Serializable {

    private static final long serialVersionUID = 1L;

    private EnterpriseSaveCommand enterprise;
    private Long userId;
    private String userName;
}
