package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.LoginLogRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.LoginLog;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.LoginLogMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 登录日志 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Repository
public class LoginLogRepositoryImpl extends ServiceImpl<LoginLogMapper, LoginLog> implements LoginLogRepository {

}
