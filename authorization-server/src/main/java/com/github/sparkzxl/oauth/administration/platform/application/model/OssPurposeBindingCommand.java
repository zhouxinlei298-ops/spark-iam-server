package com.github.sparkzxl.oauth.administration.platform.application.model;

import lombok.Getter;
import lombok.Setter;

/**
 * 服务与可信作用域到固定配置的管理命令。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Getter
@Setter
public class OssPurposeBindingCommand {

    /**
     * 配置或绑定主键，新增时为空。
     */
    private Long id;

    /**
     * 被授权的消费服务编码。
     */
    private String serviceCode;

    /**
     * 绑定作用域类型：PLATFORM或TENANT。
     */
    private String scopeType;

    /**
     * 平台固定标识或租户标识。
     */
    private String scopeId;

    /**
     * 固定OSS用途编码。
     */
    private String purpose;

    /**
     * 绑定的固定配置主键。
     */
    private Long configId;

    /**
     * 是否允许此绑定用于新写。
     */
    private boolean enabled;

    /**
     * 乐观锁版本，更新时提交读取版本。
     */
    private long version;
}
