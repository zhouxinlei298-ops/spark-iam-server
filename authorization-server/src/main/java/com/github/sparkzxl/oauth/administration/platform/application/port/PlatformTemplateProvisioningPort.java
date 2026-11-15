package com.github.sparkzxl.oauth.administration.platform.application.port;

import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateProvisioningCommand;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateFieldProvisioningCommand;

/**
 * <p>
 * 租户默认模板初始化端口。
 * </p>
 *
 * <p>platform 模板领域负责模板和模板字段的持久化；写入必须保留调用方租户上下文，
 * 并加入调用方已有事务，避免租户初始化出现部分数据。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-18
 * @see com.github.sparkzxl.oauth.administration.platform.infrastructure.adapter.PlatformTemplateProvisioningAdapter
 */
public interface PlatformTemplateProvisioningPort {

    /**
     * 批量写入默认模板及其字段。
     *
     * @param templates 模板初始化命令列表
     * @param fields    模板字段初始化命令列表
     */
    void provision(List<TemplateProvisioningCommand> templates,
                   List<TemplateFieldProvisioningCommand> fields);
}
