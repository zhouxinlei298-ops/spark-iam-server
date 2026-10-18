package org.apollo.oauth.administration.platform.application.service;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.useragent.Browser;
import cn.hutool.http.useragent.OS;
import cn.hutool.http.useragent.UserAgent;
import cn.hutool.http.useragent.UserAgentUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.mybatis.dto.DeleteDTO;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.principal.domain.repository.UserRepository;
import org.apollo.oauth.administration.principal.infrastructure.entity.User;
import org.apollo.oauth.administration.platform.application.convert.LoginLogConvert;
import org.apollo.oauth.administration.platform.application.model.LoginLogDTO;
import org.apollo.oauth.administration.platform.application.model.LoginLogSaveDTO;
import org.apollo.oauth.administration.platform.application.model.LoginLogUpdateDTO;
import org.apollo.oauth.administration.platform.application.model.LoginLogVO;
import org.apollo.oauth.administration.platform.application.model.MyLoginLogVO;
import org.apollo.oauth.administration.platform.application.service.LoginLogService;
import org.apollo.oauth.administration.platform.domain.repository.LoginLogRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.LoginLog;
import org.apollo.oauth.administration.shared.application.port.AuthenticatedUserContext;
import org.apollo.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 登录日志 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LoginLogServiceImpl implements LoginLogService {

    private static final int MY_LOGIN_LOG_LIMIT = 5;

    private static final Supplier<Stream<String>> BROWSER = () -> Stream.of(
            "Chrome", "Firefox", "Microsoft Edge", "Safari", "Opera"
    );
    private static final Supplier<Stream<String>> OPERATING_SYSTEM = () -> Stream.of(
            "Android", "Linux", "Mac OS X", "Ubuntu", "Windows 10", "Windows 8", "Windows 7", "Windows XP", "Windows Vista"
    );
    private final LoginLogRepository loginLogRepository;
    private final UserRepository userRepository;
    private final AuthenticatedUserContext authenticatedUserContext;

    private static String simplifyOperatingSystem(String operatingSystem) {
        if (StringUtils.equals(operatingSystem, "OSX")) {
            return "Mac OS X";
        }
        return OPERATING_SYSTEM.get().parallel().filter(b -> StrUtil.containsIgnoreCase(operatingSystem, b)).findAny().orElse(operatingSystem);
    }

    private static String simplifyBrowser(String browser) {
        return BROWSER.get().parallel().filter(b -> StrUtil.containsIgnoreCase(browser, b)).findAny().orElse(browser);
    }

    /**
     * 分页条件查询
     *
     * @param loginLogDto: 登录日志DTO对象
     * @param page:        分页入参
     * @return Page<LoginLogVO>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    public Page<LoginLogVO> page(Page<LoginLog> page, LoginLogDTO loginLogDto) {
        queryPageCheck(loginLogDto);
        LoginLog loginLog = convertPageQueryLoginLog(loginLogDto);
        QueryWrapper<LoginLog> queryWrapper = new QueryWrapper<>(loginLog);
        buildPageQueryWrapper(loginLog, queryWrapper);
        List<String> createdAtList = loginLogDto.getCreatedAtList();
        if (CollectionUtils.isNotEmpty(createdAtList)) {
            String startTime = createdAtList.get(0);
            String endTime = createdAtList.get(1);
            queryWrapper.lambda().ge(LoginLog::getCreatedAt, startTime);
            queryWrapper.lambda().le(LoginLog::getCreatedAt, endTime);
        }
        Page<LoginLog> loginLogPage = loginLogRepository.page(page, queryWrapper);
        return enhancePageResult(convertLoginLogVoPage(loginLogPage));
    }

    /**
     * 分页条件检查
     *
     * @param loginLogDto: 登录日志DTO对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void queryPageCheck(LoginLogDTO loginLogDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param loginLogDto: 登录日志DTO对象
     * @return LoginLog
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private LoginLog convertPageQueryLoginLog(LoginLogDTO loginLogDto) {
        return LoginLogConvert.INSTANCE.convertLoginLog(loginLogDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param loginLog:     登录日志
     * @param queryWrapper: 查询Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildPageQueryWrapper(LoginLog loginLog, QueryWrapper<LoginLog> queryWrapper) {
        queryWrapper.lambda().orderByDesc(LoginLog::getCreatedAt);
    }

    /**
     * 分页,增强返回参数追加
     *
     * @param loginLogVoPage: 分页显示VO
     * @return Page<LoginLog>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Page<LoginLogVO> enhancePageResult(Page<LoginLogVO> loginLogVoPage) {
        loginLogVoPage.getRecords().forEach(loginLogVO -> {
        });
        return loginLogVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page: 分页显示VO
     * @return Page<LoginLog>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Page<LoginLogVO> convertLoginLogVoPage(Page<LoginLog> page) {
        return LoginLogConvert.INSTANCE.convertLoginLogVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param loginLogDto: 登录日志DTO对象
     * @return List<LoginLogVO>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    public List<LoginLogVO> list(LoginLogDTO loginLogDto) {
        queryListCheck(loginLogDto);
        LoginLog loginLog = convertLoginLogListQuery(loginLogDto);
        QueryWrapper<LoginLog> queryWrapper = new QueryWrapper<>(loginLog);
        buildListQueryWrapper(loginLog, queryWrapper);
        List<LoginLog> loginLogList = loginLogRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<LoginLogVO> loginLogVOList = convertLoginLogVoList(loginLogList);
        return enhanceListResult(loginLogVOList);
    }

    /**
     * 集合条件检查
     *
     * @param loginLogDto: 登录日志DTO对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void queryListCheck(LoginLogDTO loginLogDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param loginLogDto: 登录日志DTO对象
     * @return Page<LoginLog>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private LoginLog convertLoginLogListQuery(LoginLogDTO loginLogDto) {
        return LoginLogConvert.INSTANCE.convertLoginLog(loginLogDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param loginLog:     登录日志
     * @param queryWrapper: 查询Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildListQueryWrapper(LoginLog loginLog, QueryWrapper<LoginLog> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param loginLogList: 登录日志列表
     * @return List<LoginLogVO>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    public List<LoginLogVO> convertLoginLogVoList(List<LoginLog> loginLogList) {
        return LoginLogConvert.INSTANCE.convertLoginLogVoList(loginLogList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param loginLogVOList: 登录日志VO列表
     * @return List<LoginLog>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private List<LoginLogVO> enhanceListResult(List<LoginLogVO> loginLogVOList) {
        loginLogVOList.forEach(loginLogVO -> {
        });
        return loginLogVOList;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<MyLoginLogVO> lastLoginLogList() {
        return latestByTenantAndUser(authenticatedUserContext.requiredTenantId(),
                authenticatedUserContext.requiredUserId(), MY_LOGIN_LOG_LIMIT);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<MyLoginLogVO> latestByTenantAndUser(String tenantId, Long userId, int limit) {
        ArgumentAssert.notEmpty(tenantId, "租户ID不能为空");
        ArgumentAssert.notNull(userId, "用户ID不能为空");
        int safeLimit = Math.min(Math.max(limit, 1), 20);
        List<LoginLog> loginLogList = loginLogRepository.list(new LambdaQueryWrapper<LoginLog>()
                .eq(LoginLog::getTenantId, tenantId)
                .eq(LoginLog::getUserId, userId)
                .orderByDesc(LoginLog::getLoginDate)
                .orderByDesc(LoginLog::getId)
                .last("limit " + safeLimit));
        return loginLogList.stream().map(LoginLogServiceImpl::toMyLoginLogVo).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Page<MyLoginLogVO> pageByTenantAndUser(String tenantId, Long userId, int current, int size) {
        ArgumentAssert.notEmpty(tenantId, "租户ID不能为空");
        ArgumentAssert.notNull(userId, "用户ID不能为空");
        ArgumentAssert.isTrue(current > 0, "当前页必须大于0");
        ArgumentAssert.isTrue(size > 0, "每页数量必须大于0");
        ArgumentAssert.isTrue(size <= 100, "每页数量不能超过100");

        Page<LoginLog> entityPage = loginLogRepository.page(new Page<>(current, size),
                new LambdaQueryWrapper<LoginLog>()
                        .eq(LoginLog::getTenantId, tenantId)
                        .eq(LoginLog::getUserId, userId)
                        .orderByDesc(LoginLog::getLoginDate)
                        .orderByDesc(LoginLog::getId));
        Page<MyLoginLogVO> result = new Page<>(entityPage.getCurrent(), entityPage.getSize(), entityPage.getTotal());
        result.setPages(entityPage.getPages());
        result.setRecords(entityPage.getRecords().stream()
                .map(LoginLogServiceImpl::toMyLoginLogVo)
                .collect(Collectors.toList()));
        return result;
    }

    private static MyLoginLogVO toMyLoginLogVo(LoginLog loginLog) {
        MyLoginLogVO view = new MyLoginLogVO();
        view.setLoginDate(loginLog.getLoginDate());
        view.setSuccess(Boolean.TRUE.equals(loginLog.getStatus()));
        view.setRequestIp(maskIp(loginLog.getRequestIp()));
        view.setBrowser(loginLog.getBrowser());
        view.setBrowserVersion(loginLog.getBrowserVersion());
        view.setOperatingSystem(loginLog.getOperatingSystem());
        view.setLocation(loginLog.getLocation());
        view.setDescription(loginLog.getDescription());
        return view;
    }

    private static String maskIp(String requestIp) {
        if (StringUtils.isBlank(requestIp)) {
            return "";
        }
        if (requestIp.contains(".")) {
            String[] parts = requestIp.split("\\.");
            if (parts.length == 4) {
                return parts[0] + "." + parts[1] + "." + parts[2] + ".*";
            }
            return requestIp;
        }
        if (requestIp.contains(":")) {
            String[] parts = requestIp.split(":");
            return parts.length <= 2 ? "****" : parts[0] + ":" + parts[1] + ":****";
        }
        return requestIp;
    }

    /**
     * 单条条件查询
     *
     * @param id: id
     * @return LoginLogVO
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    public LoginLogVO getById(Long id) {
        LoginLog loginLog = loginLogRepository.getById(id);
        LoginLogVO loginLogVO = convertLoginLogVo(loginLog);
        return enhanceResult(loginLogVO);
    }

    /**
     * 详情显示模型转换
     *
     * @param loginLog: 登录日志
     * @return LoginLogVO
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private LoginLogVO convertLoginLogVo(LoginLog loginLog) {
        return LoginLogConvert.INSTANCE.convertLoginLogVo(loginLog);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param loginLogVO: 登录日志VO
     * @return LoginLog
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private LoginLogVO enhanceResult(LoginLogVO loginLogVO) {
        return loginLogVO;
    }

    /**
     * 新增登录日志
     *
     * @param loginLogSaveDto 登录日志新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(LoginLogSaveDTO loginLogSaveDto) {
        saveCheck(loginLogSaveDto);
        LoginLog loginLog = convertLoginLogSaveModel(loginLogSaveDto);
        return loginLogRepository.save(loginLog);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public LoginLog save(String tenantId, Long userId, String account, String ua, String ip,
                         String location, String description) {
        User user;
        if (ObjectUtils.isNotEmpty(userId)) {
            user = userRepository.getById(userId);
        } else {
            user = userRepository.getByTenantIdAndUsername(tenantId, account);
        }
        if (user == null || !java.util.Objects.equals(tenantId, user.getTenantId())) {
            return null;
        }
        LoginLog loginLog = new LoginLog();
        loginLog.setUserId(user.getId());
        loginLog.setUserName(user.getName());
        loginLog.setAccount(user.getUsername());
        loginLog.setDescription(description);
        loginLog.setLoginDate(LocalDateTime.now());
        loginLog.setUa(ua);
        loginLog.setRequestIp(ip);
        loginLog.setCreatedBy(user.getId());
        loginLog.setUpdatedBy(user.getId());
        loginLog.setLocation(location);
        UserAgent userAgent = UserAgentUtil.parse(ua);
        Browser browser = userAgent.getBrowser();
        OS operatingSystem = userAgent.getOs();
        String browserVersion = userAgent.getVersion();
        if (browser != null) {
            loginLog.setBrowser(simplifyBrowser(browser.getName()));
        }
        if (browserVersion != null) {
            loginLog.setBrowserVersion(browserVersion);
        }
        if (operatingSystem != null) {
            loginLog.setOperatingSystem(simplifyOperatingSystem(operatingSystem.getName()));
        }
        loginLogRepository.save(loginLog);
        return null;
    }

    /**
     * 保存检查
     *
     * @param loginLogSaveDto: 登录日志保存Dto
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void saveCheck(LoginLogSaveDTO loginLogSaveDto) {

    }

    /**
     * 新增模型转换
     *
     * @param loginLogSaveDto: 登录日志保存Dto
     * @return LoginLog
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private LoginLog convertLoginLogSaveModel(LoginLogSaveDTO loginLogSaveDto) {
        return LoginLogConvert.INSTANCE.convertLoginLog(loginLogSaveDto);
    }

    /**
     * 修改登录日志
     *
     * @param loginLogUpdateDto 登录日志修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(LoginLogUpdateDTO loginLogUpdateDto) {
        updateCheck(loginLogUpdateDto);
        LoginLog loginLog = convertUpdateLoginLogModel(loginLogUpdateDto);
        LambdaUpdateWrapper<LoginLog> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(loginLog, lambdaUpdateWrapper);
        return loginLogRepository.update(loginLog, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param loginLogUpdateDto: 登录日志更新对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void updateCheck(LoginLogUpdateDTO loginLogUpdateDto) {

    }

    /**
     * 构建修改条件
     *
     * @param loginLog:      登录日志
     * @param updateWrapper: 更新Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildUpdateWrapper(LoginLog loginLog, LambdaUpdateWrapper<LoginLog> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(LoginLog::getId, loginLog.getId());
    }

    /**
     * 修改模型转换
     *
     * @param loginLogUpdateDto: 登录日志更新对象
     * @return LoginLog
     * @author zhouxinlei
     * @since 2022-12-06
     */
    public LoginLog convertUpdateLoginLogModel(LoginLogUpdateDTO loginLogUpdateDto) {
        ArgumentAssert.notNull(loginLogUpdateDto.getId(), "ID不能为空");
        return LoginLogConvert.INSTANCE.convertLoginLog(loginLogUpdateDto);
    }

    /**
     * 删除
     *
     * @param id: id
     * @return boolean
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return loginLogRepository.removeById(id);
    }

    /**
     * 批量删除
     *
     * @param deleteDto 删除入参
     * @return boolean
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteBatchByIds(DeleteDTO<Long> deleteDto) {
        ArgumentAssert.notNull(deleteDto.getIds(), "id集合不能为空");
        return loginLogRepository.removeBatchByIds(deleteDto.getIds());
    }
}
