package com.github.sparkzxl.oauth.administration.shared.application.event;

import lombok.Getter;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.OperationEnum;
import org.springframework.context.ApplicationEvent;

/**
 * 企业缓存事件
 *
 * @author zhouxinlei
 * @since 2024-03-27 09:34:46
 */
@Getter
public class EnterpriseCacheEvent extends ApplicationEvent {

    private final String tenantId;
    private final OperationEnum operation;

    /**
     * EnterpriseCacheEvent构造器。
     *
     * @param source    来源参数
     * @param tenantId  租户ID
     * @param operation operation参数
     */
    public EnterpriseCacheEvent(Object source, String tenantId, OperationEnum operation) {
        super(source);
        this.tenantId = tenantId;
        this.operation = operation;
    }
}
