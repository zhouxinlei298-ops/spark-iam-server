package org.apollo.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.mybatis.dto.DeleteDTO;
import java.util.List;
import org.apollo.oauth.administration.platform.application.model.LoginLogDTO;
import org.apollo.oauth.administration.platform.application.model.LoginLogSaveDTO;
import org.apollo.oauth.administration.platform.application.model.LoginLogUpdateDTO;
import org.apollo.oauth.administration.platform.application.model.LoginLogVO;
import org.apollo.oauth.administration.platform.application.model.MyLoginLogVO;
import org.apollo.oauth.administration.platform.infrastructure.entity.LoginLog;

/**
 * <p>
 * 登录日志 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
public interface LoginLogService {


    /**
     * 登录日志分页条件查询
     *
     * @param page         分页入参
     * @param loginLogDto: 登录日志DTO分页查询对象
     * @return Page<LoginLogVO>
     */
    Page<LoginLogVO> page(Page<LoginLog> page, LoginLogDTO loginLogDto);


    /**
     * 登录日志集合条件查询
     *
     * @param loginLogDto: 登录日志DTO查询对象
     * @return List<LoginLogVO>
     */
    List<LoginLogVO> list(LoginLogDTO loginLogDto);

    /**
     * 最新登录日志
     *
     * @return List<LoginLogVO>
     */
    List<MyLoginLogVO> lastLoginLogList();

    /**
     * 查询当前用户的最新登录记录。
     *
     * @param tenantId 租户ID
     * @param userId   用户ID
     * @param limit    返回数量
     * @return List<MyLoginLogVO>
     */
    List<MyLoginLogVO> latestByTenantAndUser(String tenantId, Long userId, int limit);

    /**
     * 分页查询当前用户的登录记录。
     *
     * @param tenantId 租户ID
     * @param userId   用户ID
     * @param current  当前页
     * @param size     每页数量
     * @return 当前用户登录记录分页
     */
    Page<MyLoginLogVO> pageByTenantAndUser(String tenantId, Long userId, int current, int size);


    /**
     * 根据id查询登录日志
     *
     * @param id id
     * @return LoginLogVO
     */
    LoginLogVO getById(Long id);

    /**
     * 新增登录日志
     *
     * @param loginLogSaveDto 登录日志新增DTO
     * @return boolean
     */
    boolean save(LoginLogSaveDTO loginLogSaveDto);

    /**
     * 记录登录日志
     *
     * @param userId      用户id
     * @param account     账号
     * @param ua          浏览器
     * @param ip          客户端IP
     * @param location    客户端地址
     * @param description 登陆描述消息
     * @param tenantId    租户ID
     * @return 登录日志
     */
    LoginLog save(String tenantId, Long userId, String account, String ua, String ip,
                  String location, String description);

    /**
     * 修改登录日志
     *
     * @param loginLogUpdateDto 登录日志修改DTO
     * @return boolean
     */
    boolean updateById(LoginLogUpdateDTO loginLogUpdateDto);


    /**
     * 根据id删除登录日志
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

    /**
     * 批量删除
     *
     * @param deleteDto 删除入参
     * @return boolean
     */
    boolean deleteBatchByIds(DeleteDTO<Long> deleteDto);

}
