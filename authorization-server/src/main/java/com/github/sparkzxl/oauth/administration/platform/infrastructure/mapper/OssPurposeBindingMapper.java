package com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPurposeBindingCommand;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssPurposeBinding;

/**
 * OSS用途绑定 Mapper 接口；绑定聚合的读写收敛在本边界内。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Mapper
public interface OssPurposeBindingMapper extends BaseMapper<OssPurposeBinding> {

    /**
     * 读取管理面用途绑定列表。
     *
     * @param page 管理分页参数
     * @return 符合条件的记录列表，无匹配记录时为空
     */
    Page<OssPurposeBindingCommand> findManagementBindings(Page<OssPurposeBindingCommand> page);

    /**
     * 读取单条管理面用途绑定。
     *
     * @param id 绑定主键
     * @return 匹配的绑定，无匹配记录时为 null
     */
    OssPurposeBindingCommand findManagementBinding(@Param("id") Long id);

    /**
     * 读取指定作用域全部启用绑定。
     *
     * @param scopeType 作用域类型参数
     * @param enabled   启用标记
     * @return 结果列表，无匹配记录时为空
     */
    List<OssPurposeBindingCommand> findEnabledScopeBindings(
            @Param("scopeType") String scopeType, @Param("enabled") Integer enabled);

    /**
     * 查询固定身份的用途绑定数量，供租户初始化幂等写入。
     *
     * @param serviceCode 授权消费服务编码
     * @param scopeType   作用域类型
     * @param scopeId     作用域标识
     * @param purpose     OSS用途编码
     * @return 匹配绑定数量
     */
    Long countBindingIdentity(@Param("serviceCode") String serviceCode,
                              @Param("scopeType") String scopeType,
                              @Param("scopeId") String scopeId,
                              @Param("purpose") String purpose);

    /**
     * 读取指定作用域的用途绑定。
     *
     * @param scopeType 作用域类型
     * @param scopeId   作用域标识
     * @return 租户级用途绑定列表
     */
    List<OssPurposeBindingCommand> findTenantBindings(@Param("scopeType") String scopeType,
                                                      @Param("scopeId") String scopeId);

    /**
     * 删除指定作用域的用途绑定。
     *
     * @param scopeType 作用域类型
     * @param scopeId   作用域标识
     * @return 实际删除行数
     */
    int deleteTenantBindings(@Param("scopeType") String scopeType,
                             @Param("scopeId") String scopeId);

    /**
     * 仅在停用且乐观锁版本匹配时删除用途绑定。
     *
     * @param id      绑定主键
     * @param version 调用方持有的乐观锁版本
     * @return 实际删除行数；返回0表示绑定不存在、已变化或仍处于启用状态
     */
    int deleteDisabledBinding(@Param("id") Long id, @Param("version") Long version);

    /**
     * 统计配置的绑定引用。
     *
     * @param configId 全局存储配置主键
     * @return 匹配条件的记录数量
     */
    Long countByConfigId(@Param("configId") Long configId);

    /**
     * 读取指定服务启用中的用途绑定，供发布范围一致性校验。
     *
     * @param serviceCode 授权消费服务身份
     * @param enabled     启用状态编码
     * @return 符合条件的记录列表，无匹配记录时为空
     */
    List<java.util.Map<String, Object>> findServiceBindings(
            @Param("serviceCode") String serviceCode,
            @Param("enabled") Integer enabled);

    /**
     * 登记不可变身份的用途绑定。
     *
     * @param id              待保存或读取的记录主键
     * @param serviceCode     授权消费服务身份
     * @param scopeType       明确的平台或租户作用域类型
     * @param scopeId         经过校验的作用域身份
     * @param purpose         受控OSS用途编码
     * @param configId        全局存储配置主键
     * @param enabled         目标或绑定启用标记
     * @param initialRevision 初始业务修订版本
     * @param initialVersion  初始乐观锁版本
     * @param createdAt       记录创建的UTC时间
     * @param actor           可信操作主体标识
     * @return 实际影响行数；条件更新返回0表示版本、状态或租约不匹配
     */
    int insertBinding(
            @Param("id") Long id,
            @Param("serviceCode") String serviceCode,
            @Param("scopeType") String scopeType,
            @Param("scopeId") String scopeId,
            @Param("purpose") String purpose,
            @Param("configId") Long configId,
            @Param("enabled") Integer enabled,
            @Param("initialRevision") Long initialRevision,
            @Param("initialVersion") Long initialVersion,
            @Param("createdAt") LocalDateTime createdAt,
            @Param("actor") String actor);

    /**
     * 仅绑定身份与版本均匹配时更新目标配置和状态。
     *
     * @param configId    全局存储配置主键
     * @param enabled     目标或绑定启用标记
     * @param updatedAt   记录更新的UTC时间
     * @param actor       可信操作主体标识
     * @param id          待保存或读取的记录主键
     * @param version     预期的乐观锁版本
     * @param serviceCode 授权消费服务身份
     * @param scopeType   明确的平台或租户作用域类型
     * @param scopeId     经过校验的作用域身份
     * @param purpose     受控OSS用途编码
     * @return 实际影响行数；条件更新返回0表示版本、状态或租约不匹配
     */
    int updateBinding(
            @Param("configId") Long configId,
            @Param("enabled") Integer enabled,
            @Param("updatedAt") LocalDateTime updatedAt,
            @Param("actor") String actor,
            @Param("id") Long id,
            @Param("version") Long version,
            @Param("serviceCode") String serviceCode,
            @Param("scopeType") String scopeType,
            @Param("scopeId") String scopeId,
            @Param("purpose") String purpose);
}
