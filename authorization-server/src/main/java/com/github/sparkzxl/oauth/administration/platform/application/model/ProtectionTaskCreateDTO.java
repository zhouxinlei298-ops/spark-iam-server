package com.github.sparkzxl.oauth.administration.platform.application.model;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * 保护批量任务创建请求。
 *
 * @author zhouxinlei
 * @since 2026-10-13
 */
@Getter
@Setter
@Accessors(chain = true)
public class ProtectionTaskCreateDTO {

    private String operationType;
    private String reasonCode;
    private String approvedBy;
}
