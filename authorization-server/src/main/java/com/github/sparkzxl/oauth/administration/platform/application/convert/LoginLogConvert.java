package com.github.sparkzxl.oauth.administration.platform.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.LoginLogDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.LoginLogSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.LoginLogUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.LoginLogVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.LoginLog;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 登录日志 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Mapper
public interface LoginLogConvert {

    LoginLogConvert INSTANCE = Mappers.getMapper(LoginLogConvert.class);

    /**
     * loginLogDto转换为LoginLog
     *
     * @param loginLogDto 登录日志DTO对象
     * @return LoginLog
     */
    LoginLog convertLoginLog(LoginLogDTO loginLogDto);

    /**
     * loginLogSaveDto转换为LoginLog
     *
     * @param loginLogSaveDto 登录日志保存对象
     * @return LoginLog
     */
    LoginLog convertLoginLog(LoginLogSaveDTO loginLogSaveDto);

    /**
     * loginLogUpdateDto转换为LoginLog
     *
     * @param loginLogUpdateDto 登录日志更新对象
     * @return LoginLog
     */
    LoginLog convertLoginLog(LoginLogUpdateDTO loginLogUpdateDto);

    /**
     * LoginLog转换为LoginLogVO
     *
     * @param loginLog 登录日志DTO对象
     * @return LoginLogVO
     */
    LoginLogVO convertLoginLogVo(LoginLog loginLog);

    /**
     * loginLog列表转换为LoginLogVO列表
     *
     * @param loginLogList 登录日志列表
     * @return List<LoginLogVO>
     */
    List<LoginLogVO> convertLoginLogVoList(List<LoginLog> loginLogList);

    /**
     * 登录日志分页对象转换为LoginLogVO分页对象
     *
     * @param page 登录日志分页对象
     * @return Page<LoginLogVO>
     */
    Page<LoginLogVO> convertLoginLogVoPage(Page<LoginLog> page);
}
