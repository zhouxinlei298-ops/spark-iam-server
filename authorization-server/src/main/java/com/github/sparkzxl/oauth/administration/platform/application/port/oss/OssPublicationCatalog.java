package com.github.sparkzxl.oauth.administration.platform.application.port.oss;

import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPublicationTargetCommand;

/**
 * 全局发布目标及范围持久化端口；不依赖Center自身运行时消费。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
public interface OssPublicationCatalog {

    /**
     * 读取已启用的受控发布目标。
     *
     * @return 匹配记录列表，没有记录时为空
     */
    List<OssPublicationTargetDefinition> enabledTargets();

    /**
     * 读取已启用或仍有未确认任务的目标。
     *
     * @return 匹配记录列表，没有记录时为空
     */
    List<OssPublicationTargetDefinition> dispatchableTargets();

    /**
     * 读取显式挂载指定配置的目标。
     *
     * @param configId 全局存储配置主键
     * @return 匹配记录列表，没有记录时为空
     */
    List<OssPublicationTargetDefinition> forConfig(long configId);

    /**
     * 读取指定服务的启用目标。
     *
     * @param serviceCode 授权消费服务身份
     * @return 匹配记录列表，没有记录时为空
     */
    List<OssPublicationTargetDefinition> forService(String serviceCode);

    /**
     * 查询管理记录列表。
     *
     * @return 匹配记录列表，没有记录时为空
     */
    List<OssPublicationTargetCommand> list();

    /**
     * 保存管理定义并保护版本及引用约束。
     *
     * @param actor   可信操作主体标识
     * @param command 经过校验的应用层管理命令
     * @return 已保存配置及各目标发布回执
     */
    OssPublicationTargetDefinition save(OssPublicationTargetCommand command, String actor);

    /**
     * 删除已停用且无启用用途绑定引用的发布目标；远端已发布文档不随删除清理，
     * 由快照有效期自然失效，避免删除动作引入新的远端写入面。
     *
     * @param id      受控发布目标主键
     * @param version 读取目标时获得的原版本号
     * @param actor   可信操作主体标识
     */
    void delete(long id, long version, String actor);
}
