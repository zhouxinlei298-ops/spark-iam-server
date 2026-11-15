package com.github.sparkzxl.oauth.administration.platform.application.port.oss;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPublicationStatus;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPurposeBindingCommand;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageConfigQuery;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageDefinition;

/**
 * 管理面持久化端口，不向上层暴露Entity、Mapper或凭据。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
public interface OssManagementRepository {

    /**
     * 分页查询管理记录，由 MyBatis-Plus 分页插件统一生成总数与分页语句。
     *
     * @param page  分页参数
     * @param query 管理查询条件
     * @return 匹配配置分页结果
     */
    Page<OssStorageDefinition> page(Page<OssStorageDefinition> page, OssStorageConfigQuery query);

    /**
     * 按主键读取管理配置。
     *
     * @param id 全局存储配置主键
     * @return 配置定义，记录不存在时返回null
     */
    OssStorageDefinition find(long id);

    /**
     * 以原版本 CAS 取得管理配置修改权，必须参与当前可写事务。
     *
     * @param id 全局存储配置主键
     * @return 原版本定义（数据库已预留下一版本），记录不存在时返回null
     */
    OssStorageDefinition claimVersion(long id);

    /**
     * 检查配置是否存在历史记录或任务引用。
     *
     * @param id 全局存储配置主键
     * @return 存在引用时返回true
     */
    boolean referenced(long id);

    /**
     * 查询OSS用途字典的当前启用状态。
     *
     * @param purpose 受控用途编码
     * @return 字典存在且启用时返回true
     */
    boolean purposeEnabled(String purpose);

    /**
     * 查询OSS选项字典的当前启用状态。
     *
     * @param dataType 受控OSS字典类型
     * @param code     受控选项编码
     * @return 字典存在且启用时返回true
     */
    boolean dictionaryEnabled(String dataType, String code);

    /**
     * 检查指定配置版本的最近私有桶验证结果，旧版本结论不得复用。
     *
     * @param configId 全局存储配置主键
     * @param revision 待确认的配置版本
     * @return 最近任务成功且确认私有桶时返回true
     */
    boolean privateBucketVerified(long configId, long revision);

    /**
     * 保存配置定义，拒绝乐观锁冲突。
     *
     * @param definition 经校验的存储配置定义
     * @param actor      可信操作主体标识
     * @return 保存后的配置定义
     */
    OssStorageDefinition save(OssStorageDefinition definition, String actor);

    /**
     * 按调用方持有的版本删除尚未引用的配置。
     *
     * @param id      全局存储配置主键
     * @param version 调用方持有的乐观锁版本
     */
    void delete(long id, long version);

    /**
     * 分页读取管理面服务及作用域绑定。
     *
     * @param page 管理分页参数
     * @return 用途绑定分页
     */
    Page<OssPurposeBindingCommand> bindings(Page<OssPurposeBindingCommand> page);

    /**
     * 完整读取启用的平台默认绑定，业务初始化不使用管理分页。
     *
     * @return 结果列表，无匹配记录时为空
     */
    List<OssPurposeBindingCommand> enabledPlatformBindings();

    /**
     * 保存用途绑定并拒绝身份或版本冲突。
     *
     * @param command 经校验的绑定命令
     * @param actor   可信操作主体标识
     */
    void saveBinding(OssPurposeBindingCommand command, String actor);

    /**
     * 删除已停用且版本匹配的用途绑定。
     *
     * @param id      受控绑定主键
     * @param version 调用方持有的乐观锁版本
     * @return 被删除绑定的消费服务编码，用于登记发布任务收殓快照
     */
    String deleteBinding(long id, long version);

    /**
     * 读取指定目标的已分配版本与回读确认状态。
     *
     * @param target 已登记的受控发布目标
     * @return 数据库及Nacos回读状态，不代表消费端生效
     */
    OssPublicationStatus publicationStatus(OssPublicationTargetDefinition target);
}
