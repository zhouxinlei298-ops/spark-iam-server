package org.apollo.oauth.administration.identity.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.mybatis.dto.DeleteDTO;
import java.util.List;
import org.apollo.oauth.administration.access.application.model.*;
import org.apollo.oauth.administration.application.application.model.*;
import org.apollo.oauth.administration.identity.application.model.*;
import org.apollo.oauth.administration.identity.application.model.UserDetailInfo;
import org.apollo.oauth.administration.identity.application.model.UserPageVO;
import org.apollo.oauth.administration.identity.application.model.UserVO;
import org.apollo.oauth.administration.identity.infrastructure.entity.User;
import org.apollo.oauth.administration.organization.application.model.*;
import org.apollo.oauth.administration.platform.application.model.*;
import org.apollo.oauth.administration.sociallogin.application.model.*;

/**
 * <p>
 * 用户信息 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
public interface UserService {


    /**
     * 用户信息分页条件查询
     *
     * @param page     分页入参
     * @param userDto: 用户信息DTO分页查询对象
     * @return Page<UserVO>
     */
    Page<UserPageVO> page(Page<User> page, UserDTO userDto);

    /**
     * 用户信息集合条件查询
     *
     * @param userDto: 用户信息DTO查询对象
     * @return List<UserVO>
     */
    List<UserVO> list(UserDTO userDto);

    /**
     * 普通管理展示列表，最多返回500条主记录。
     * @param userDto 用户信息DTO查询对象
     * @return List<UserVO>
     */
    List<UserVO> listForManagement(UserDTO userDto);

    /**
     * 根据id查询用户信息
     *
     * @param id id
     * @return UserVO
     */
    UserVO getById(Long id);

    /**
     * 按用户 ID 查询身份自服务需要的个人资料。
     *
     * <p>与 {@link #getById(Long)} 的区别：不组装管理面用户视图，因此不查询 RBAC 数据
     * （{@code rbacData}）、状态名、职位与审计字段，只返回 BFF 会话装配使用的资料字段。
     * {@code email} 与 {@code phoneNumber} 为受保护字段，由读投影回填掩码值。
     * 主体已失效（查不到用户）时抛出 {@code LoginExpireException}，由全局异常处理器转换为 401 语义的响应，
     * 避免调用方拿到一份空资料继续初始化会话。</p>
     *
     * @param id 用户 id
     * @return 个人资料视图
     * @throws com.github.sparkzxl.core.support.LoginExpireException 用户不存在（登录主体已失效）时抛出
     */
    PersonalInfo getPersonalInfo(Long id);

    /**
     * 根据用户编码查询用户详情
     *
     * @param code 用户编码
     * @return UserVO
     */
    UserVO getByCode(String code);

    /**
     * 根据手机号和租户ID查询用户信息
     *
     * @param phoneNumber 手机号
     * @return UserVO
     */
    UserVO getByPhoneNumber(String phoneNumber);

    /**
     * 根据手机号、组织ID、加密手机号查询用户信息
     *
     * @param phoneNumber    手机号
     * @param organizationId 组织ID
     * @return UserVO
     */
    UserVO getByPhoneNumberAndOrganizationId(String phoneNumber, Long organizationId);

    /**
     * 新增用户信息
     *
     * @param userSaveDto 用户信息新增DTO
     * @return Long
     */
    Long save(UserSaveDTO userSaveDto);


    /**
     * 在同一事务中修改用户基本资料、受保护字段、扩展属性和RBAC关联。
     *
     * @param userUpdateDto 用户资料、权限模型及受保护字段清空指令
     * @return 已修改用户的ID
     */
    Long updateById(UserUpdateDTO userUpdateDto);

    /**
     * 修改用户基本信息
     *
     * @param basicInfoUpdateDto 用户基本信息更新对象
     * @return Long
     */
    Long updateUserBasicInfo(UserBasicInfoUpdateDTO basicInfoUpdateDto);

    /**
     * 修改登录用户自服务资料。
     *
     * <p>与 {@link #updateUserBasicInfo(UserBasicInfoUpdateDTO)} 不同，本方法只接受公开资料字段，
     * 不接收邮箱、手机号、账号、租户等身份或受保护字段。</p>
     *
     * @param profileUpdateDto 登录用户资料更新对象
     * @param userId           用户ID
     * @return Long
     */
    Long updateMyProfile(Long userId, MyProfileUpdateDTO profileUpdateDto);

    /**
     * 修改登录用户邮箱。
     *
     * <p>该方法仅供受信任的自服务应用服务在验证码校验通过后调用，并校验用户仍属于传入租户。
     * 邮箱写入必须经过受保护字段事务；目标已通过验证码确认，成功后标记为已验证。</p>
     *
     * @param userId   当前登录用户 ID
     * @param tenantId 可信登录租户 ID
     * @param email    新邮箱
     * @return 用户 ID
     */
    Long updateMyEmail(Long userId, String tenantId, String email);

    /**
     * 修改登录用户手机号。
     *
     * <p>该方法仅供受信任的自服务应用服务在验证码校验通过后调用，并校验用户仍属于传入租户。
     * 手机号写入必须经过受保护字段事务；目标已通过验证码确认，成功后标记为已验证。</p>
     *
     * @param userId      当前登录用户 ID
     * @param tenantId    可信登录租户 ID
     * @param phoneNumber 新手机号
     * @return 用户 ID
     */
    Long updateMyPhoneNumber(Long userId, String tenantId, String phoneNumber);


    /**
     * 根据id删除用户信息
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

    /**
     * 根据id物理删除用户信息
     *
     * @param id id
     * @return boolean
     */
    boolean deletePhysicalById(Long id);

    /**
     * 批量删除
     *
     * @param deleteDto 删除入参
     * @return boolean
     */
    boolean deleteBatchByIds(DeleteDTO<Long> deleteDto);

    /**
     * 修改密码
     *
     * @param userPasswordDto 用户密码修改对象
     * @return boolean
     */
    boolean changePassword(UserPasswordDTO userPasswordDto);

    /**
     * 忘记密码修改
     *
     * @param forgotPasswordDto 忘记密码修改对象
     * @return boolean
     */
    boolean forgotPassword(ForgotPasswordDTO forgotPasswordDto);

    /**
     * 重置用户密码
     *
     * @param resetUserPasswordDto 重置用户密码对象
     * @return boolean
     */
    boolean resetPassword(ResetUserPasswordDTO resetUserPasswordDto);

    /**
     * 根据用户账号信息
     *
     * @param username 用户账号
     * @return UserVO
     */
    UserVO getByUsername(String username);

    /**
     * 用户扩展信息修改
     *
     * @param userUpdateDto 用户信息更新对象
     * @return Boolean
     */
    Boolean updateCustomData(UserUpdateDTO userUpdateDto);

    /**
     * 注册用户
     *
     * @param userRegistrationDto 用户注册对象
     * @return Long
     */
    Long registerUser(UserRegistrationDTO userRegistrationDto);

    /**
     * 按可信租户查询全量用户信息。
     *
     * @param tenantId 租户 ID
     * @param username 用户账号
     * @return UserDetailInfo
     */
    UserDetailInfo getDetailByTenantIdAndUsername(String tenantId, String username);

}
