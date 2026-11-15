package com.github.sparkzxl.oauth.administration.principal.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacDataCriteria;
import com.github.sparkzxl.mybatis.base.service.SuperCacheService;
import java.util.List;
import java.util.Map;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;

/**
 * <p>
 * 用户信息 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 * @see User
 * @see RbacDataCriteria
 */
public interface UserRepository extends SuperCacheService<User> {

    /**
     * 按主键读取用户，显式忽略租户行拦截；调用方负责租户一致性校验。
     *
     * @param id 用户主键
     * @return 用户；不存在或已逻辑删除时为 null
     */
    User getByIdIgnoreTenant(Long id);

    /**
     * 按用户ID和当前版本更新基本资料，成功时将数据库版本递增一次。
     *
     * <p>不修改密码、用户编码、租户或联系方式验证状态。职位状态未提交时保留原值。</p>
     *
     * @param user           已读取并校验的用户资料，携带当前版本
     * @param contactUpdates 保护流程确认的EMAIL/PHONE变更；缺少键表示保留，值为null表示清空
     * @return 更新成功为true；记录不存在或版本不匹配为false
     */
    boolean updateProfile(User user, Map<String, String> contactUpdates);

    /**
     * 按显式租户与固定内部主体读取启用用户，不使用调用者账号重新选择主体。
     *
     * @param tenantId  已验证的租户标识
     * @param subjectId 同租户固定内部主体标识
     * @return 同租户启用且未删除的用户；无匹配时返回 null
     */
    User getActiveRecoverySubject(String tenantId, Long subjectId);

    /**
     * 在已有可写事务内读取并严格复核持久化渠道快照、验证状态及版本，再原子改密。
     * email 是行快照而非投递地址；并发变更返回 false，读取后的并发变更由原版本条件更新拒绝。
     *
     * @param expected        包含可信租户、主体、启动版本及持久化渠道的用户快照
     * @param encodedPassword 已编码的新密码，禁止传入明文
     * @return 密码和版本同步更新成功返回 true；参数无效或条件不匹配返回 false
     */
    boolean updateRecoveryPassword(User expected, String encodedPassword);

    /**
     * 获取租户IDAnd用户名。
     *
     * @param tenantId 租户ID
     * @param username 用户名参数
     * @return 处理结果
     */
    User getByTenantIdAndUsername(String tenantId, String username);

    /**
     * 读取凭据校验所需的同租户、未删除用户，包含停用账号。
     *
     * <p>该读取只供认证适配器在完成密码校验后判断账号状态；其它业务查询仍使用
     * {@link #getByTenantIdAndUsername(String, String)}，不得据此把停用账号暴露给管理或授权查询。</p>
     *
     * @param tenantId 已验证的租户标识
     * @param username 待校验登录账号
     * @return 同租户、未删除且包含停用状态的用户；无匹配时返回 null
     */
    User getCredentialVerificationSubject(String tenantId, String username);

    /**
     * 根据用户编码查询用户详情
     *
     * @param code 用户编码
     * @return User
     */
    User getByCode(String code);

    /**
     * 统计租户IDAnd用户名。
     *
     * @param tenantId 租户ID
     * @param username 用户名参数
     * @return 数量
     */
    long countByTenantIdAndUsername(String tenantId, String username);

    /**
     * 获取租户下的用户数量
     *
     * @param tenantIdList 租户id列表
     * @return Map<String, Integer>
     */
    Map<String, Integer> listByTenantIdList(List<String> tenantIdList);

    /**
     * 根据组织id集合查询用户列表
     *
     * @param organizationIdList 组织id集合
     * @return List<User>
     */
    List<User> listByOrganizationIdList(List<Long> organizationIdList);

    /**
     * 按RBAC结构化条件分页查询用户。
     *
     * <p>RBAC EXISTS条件由UserMapper.xml统一管理；tenantId必须是已校验的当前租户。</p>
     *
     * @param page         MyBatis Plus分页参数
     * @param queryWrapper 基础用户条件、扩展ID条件和保护字段检索条件
     * @param rbacDataQuery RBAC结构化查询条件
     * @param tenantId     已校验的当前租户ID
     * @return 用户分页结果
     */
    Page<User> pageByRbac(Page<User> page, QueryWrapper<User> queryWrapper,
                          RbacDataCriteria rbacDataQuery, String tenantId);

}
