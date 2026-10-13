package org.apollo.oauth.administration.api.sociallogin;

import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 第三方登录用户账号分页查询对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ThirdLoginUserAccountPageQuery implements Serializable {

    private static final long serialVersionUID = 1L;

    private long current;
    private long size;
    private String tenantId;
    private String uuid;
    private String platform;
    private String mobile;
    private String userName;
    private String nickName;
    private Boolean activeStatus;
    private String callbackId;
    private List<Long> userIdList;
}
