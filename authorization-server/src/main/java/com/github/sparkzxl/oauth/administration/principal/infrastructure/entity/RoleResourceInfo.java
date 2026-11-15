package com.github.sparkzxl.oauth.administration.principal.infrastructure.entity;

import java.io.Serializable;
import lombok.Data;

/**
 * 角色路径
 *
 * @author charles.zhou
 * @since 2020-08-02 22:02:47
 */
@Data
public class RoleResourceInfo implements Serializable {

    private static final long serialVersionUID = -3061987619691089917L;
    private String roleCode;

    private String path;

}
