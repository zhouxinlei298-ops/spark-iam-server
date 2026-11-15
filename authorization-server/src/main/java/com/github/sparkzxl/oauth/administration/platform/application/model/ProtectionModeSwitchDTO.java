package com.github.sparkzxl.oauth.administration.platform.application.model;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * 保护运行模式切换请求。
 *
 * @author zhouxinlei
 * @since 2026-10-13
 */
@Getter
@Setter
@Accessors(chain = true)
public class ProtectionModeSwitchDTO {

    private Long expectedVersion;
    private String featureStatus;
    private String runtimeMode;
    /**
     * 待确认切换的一键任务 ID；为空表示只切换运行模式。
     *
     * <p>数据状态摘要由服务端按任务事实推导，不接受请求方提交，避免前端猜测保护模式和数据形态。</p>
     */
    private String taskId;
    private String operationType;
    private String reasonCode;
    private String approvedBy;
}
