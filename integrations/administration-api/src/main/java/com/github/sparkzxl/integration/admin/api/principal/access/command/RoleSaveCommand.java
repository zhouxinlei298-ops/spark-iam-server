package com.github.sparkzxl.integration.admin.api.principal.access.command;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 角色保存命令对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoleSaveCommand implements Serializable {

    private static final long serialVersionUID = 1L;

    private String type;
    private String code;
    private String name;
    private String describe;
    private Boolean status;
    private Boolean editStatus;
}
