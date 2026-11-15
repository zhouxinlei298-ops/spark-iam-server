package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.github.sparkzxl.oauth.administration.platform.application.service.TenantDataDeletionService;
import com.github.sparkzxl.oauth.administration.platform.application.service.TenantOssBootstrapProvisioner;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantAuthPolicyProjectionProvider;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantLoginPolicyProvisioner;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantPasskeyRpConfigApplicationService;
import com.github.sparkzxl.oauth.administration.authentication.application.port.AuthenticationFlowProvisioningPort;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.application.convert.TenantInfoConvert;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapPlan;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantInfoDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantInfoSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantInfoUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantInfoVO;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;
import com.github.sparkzxl.oauth.administration.shared.application.port.RequestContextScope;
import com.github.sparkzxl.oauth.administration.shared.domain.model.TenantSlug;
import com.github.sparkzxl.oauth.administration.shared.domain.exception.CreationRequestConflictException;
import com.github.sparkzxl.oauth.administration.shared.domain.service.RequestKeyDeriver;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 租户信息 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TenantInfoServiceImpl implements TenantInfoService {

    private final TenantInfoRepository tenantInfoRepository;
    private final UserRepository userRepository;
    private final AuthenticationFlowProvisioningPort tenantAuthenticationFlowProvisioner;
    private final TenantLoginPolicyProvisioner tenantLoginPolicyProvisioner;
    private final TenantPasskeyRpConfigApplicationService tenantPasskeyRpConfigApplicationService;
    private final TenantBootstrapPlanService tenantBootstrapPlanService;
    private final TenantBootstrapPlanApplier tenantBootstrapPlanApplier;
    private final TenantDataDeletionService tenantDataDeletionService;
    private final TenantOssBootstrapProvisioner tenantOssBootstrapProvisioner;
    /**
     * 租户资料变化后必须失效登录页策略投影，避免旧资料/旧策略继续生效。
     */
    private final TenantAuthPolicyProjectionProvider tenantAuthPolicyProjectionProvider;
    private final RequestContextScope requestContextScope;

    /**
     * 分页条件查询
     *
     * @param tenantInfoDto 租户信息DTO对象
     * @param page 分页入参
     * @return Page<TenantInfoVO>
     * @author zhouxinlei
     * @since 2023-04-25
     */
    @Override
    public Page<TenantInfoVO> page(Page<TenantInfo> page, TenantInfoDTO tenantInfoDto) {
        queryPageCheck(tenantInfoDto);
        TenantInfo tenantInfo = convertPageQueryTenantInfo(tenantInfoDto);
        QueryWrapper<TenantInfo> queryWrapper = new QueryWrapper<>(tenantInfo);
        buildPageQueryWrapper(tenantInfo, queryWrapper);
        Page<TenantInfo> tenantInfoPage = tenantInfoRepository.page(page, queryWrapper);
        return enhancePageResult(convertTenantInfoVoPage(tenantInfoPage));
    }

    /**
     * 分页条件检查
     *
     * @param tenantInfoDto 租户信息DTO对象
     * @author zhouxinlei
     * @since 2023-04-25
     */
    private void queryPageCheck(TenantInfoDTO tenantInfoDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param tenantInfoDto 租户信息DTO对象
     * @return TenantInfo
     * @author zhouxinlei
     * @since 2023-04-25
     */
    private TenantInfo convertPageQueryTenantInfo(TenantInfoDTO tenantInfoDto) {
        return TenantInfoConvert.INSTANCE.convertTenantInfo(tenantInfoDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param tenantInfo 租户信息
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2023-04-25
     */
    private void buildPageQueryWrapper(TenantInfo tenantInfo, QueryWrapper<TenantInfo> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param tenantInfoVoPage 分页显示VO
     * @return Page<TenantInfo>
     * @author zhouxinlei
     * @since 2023-04-25
     */
    private Page<TenantInfoVO> enhancePageResult(Page<TenantInfoVO> tenantInfoVoPage) {
        if (CollectionUtils.isEmpty(tenantInfoVoPage.getRecords())) {
            return tenantInfoVoPage;
        }
        List<String> tenantIdList = tenantInfoVoPage.getRecords().stream()
                .map(TenantInfoVO::getTenantId)
                .collect(Collectors.toList());
        Map<String, Integer> userCountMap = userRepository.listByTenantIdList(tenantIdList);
        tenantInfoVoPage.getRecords().forEach(tenantInfoVo -> {
            String tenantId = tenantInfoVo.getTenantId();
            Integer userCount = userCountMap.getOrDefault(tenantId, 0);
            tenantInfoVo.setUserCount(userCount);
        });
        return tenantInfoVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<TenantInfo>
     * @author zhouxinlei
     * @since 2023-04-25
     */
    private Page<TenantInfoVO> convertTenantInfoVoPage(Page<TenantInfo> page) {
        return TenantInfoConvert.INSTANCE.convertTenantInfoVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param tenantInfoDto 租户信息DTO对象
     * @return List<TenantInfoVO>
     * @author zhouxinlei
     * @since 2023-04-25
     */
    @Override
    public List<TenantInfoVO> list(TenantInfoDTO tenantInfoDto) {
        queryListCheck(tenantInfoDto);
        TenantInfo tenantInfo = convertTenantInfoListQuery(tenantInfoDto);
        QueryWrapper<TenantInfo> queryWrapper = new QueryWrapper<>(tenantInfo);
        buildListQueryWrapper(tenantInfo, queryWrapper);
        List<TenantInfo> tenantInfoList = tenantInfoRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<TenantInfoVO> tenantInfoVoList = convertTenantInfoVoList(tenantInfoList);
        return enhanceListResult(tenantInfoVoList);
    }

    /**
     * 集合条件检查
     *
     * @param tenantInfoDto 租户信息DTO对象
     * @author zhouxinlei
     * @since 2023-04-25
     */
    private void queryListCheck(TenantInfoDTO tenantInfoDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param tenantInfoDto 租户信息DTO对象
     * @return Page<TenantInfo>
     * @author zhouxinlei
     * @since 2023-04-25
     */
    private TenantInfo convertTenantInfoListQuery(TenantInfoDTO tenantInfoDto) {
        return TenantInfoConvert.INSTANCE.convertTenantInfo(tenantInfoDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param tenantInfo 租户信息
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2023-04-25
     */
    private void buildListQueryWrapper(TenantInfo tenantInfo, QueryWrapper<TenantInfo> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param tenantInfoList 租户信息列表
     * @return List<TenantInfoVO>
     * @author zhouxinlei
     * @since 2023-04-25
     */
    public List<TenantInfoVO> convertTenantInfoVoList(List<TenantInfo> tenantInfoList) {
        return TenantInfoConvert.INSTANCE.convertTenantInfoVoList(tenantInfoList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param tenantInfoVoList 租户信息VO列表
     * @return List<TenantInfo>
     * @author zhouxinlei
     * @since 2023-04-25
     */
    private List<TenantInfoVO> enhanceListResult(List<TenantInfoVO> tenantInfoVoList) {
        List<String> tenantIdList = tenantInfoVoList.stream().map(TenantInfoVO::getTenantId).collect(Collectors.toList());
        Map<String, Integer> userCountMap = userRepository.listByTenantIdList(tenantIdList);
        tenantInfoVoList.forEach(tenantInfoVo -> {
            String tenantId = tenantInfoVo.getTenantId();
            Integer userCount = userCountMap.getOrDefault(tenantId, 0);
            tenantInfoVo.setUserCount(userCount);
        });
        return tenantInfoVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return TenantInfoVO
     * @author zhouxinlei
     * @since 2023-04-25
     */
    @Override
    public TenantInfoVO getById(Long id) {
        TenantInfo tenantInfo = tenantInfoRepository.getById(id);
        TenantInfoVO tenantInfoVo = convertTenantInfoVo(tenantInfo);
        return enhanceResult(tenantInfoVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param tenantInfo 租户信息
     * @return TenantInfoVO
     * @author zhouxinlei
     * @since 2023-04-25
     */
    private TenantInfoVO convertTenantInfoVo(TenantInfo tenantInfo) {
        return TenantInfoConvert.INSTANCE.convertTenantInfoVo(tenantInfo);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param tenantInfoVo 租户信息VO
     * @return TenantInfo
     * @author zhouxinlei
     * @since 2023-04-25
     */
    private TenantInfoVO enhanceResult(TenantInfoVO tenantInfoVo) {
        return tenantInfoVo;
    }

    /**
     * 使用分步向导契约聚合初始化新租户。
     *
     * @param tenantInfoSaveDto 租户初始化对象
     * @return boolean
     * @author zhouxinlei
     * @since 2026-10-08
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean bootstrap(TenantInfoSaveDTO tenantInfoSaveDto) {
        boolean generatedTenantId = StringUtils.isBlank(tenantInfoSaveDto.getTenantId());
        bootstrapCheck(tenantInfoSaveDto);
        TenantBootstrapPlan bootstrapPlan = tenantBootstrapPlanService.prepare(tenantInfoSaveDto);
        TenantInfo tenantInfo = convertTenantInfoSaveModel(tenantInfoSaveDto);
        return requestContextScope.runAsTenant(tenantInfo.getTenantId(), () -> {
            boolean saved;
            try {
                saved = tenantInfoRepository.save(tenantInfo);
            } catch (CreationRequestConflictException exception) {
                if (!generatedTenantId) {
                    ArgumentAssert.isTrue(false, exception.getMessage());
                }
                throw exception;
            }
            if (saved) {
                tenantAuthenticationFlowProvisioner.initializeDefaultFlows(tenantInfo.getTenantId());
                tenantLoginPolicyProvisioner.provisionDefault(tenantInfo.getTenantId());
                tenantPasskeyRpConfigApplicationService.provisionDefault(tenantInfo.getTenantId());
                tenantOssBootstrapProvisioner.provision(tenantInfo.getTenantId(), tenantInfoSaveDto.getOss());
                // 新租户的默认登录策略刚写入：此时失效投影，确保首个公开请求读到的是默认策略而不是负缓存。
                tenantAuthPolicyProjectionProvider.evict(tenantInfo.getTenantId());
                tenantBootstrapPlanApplier.apply(tenantInfo, bootstrapPlan);
            }
            return saved;
        });
    }

    /**
     * 初始化检查
     *
     * @param tenantInfoSaveDto 租户信息保存Dto
     * @author zhouxinlei
     * @since 2023-04-25
     */
    private void bootstrapCheck(TenantInfoSaveDTO tenantInfoSaveDto) {
        ArgumentAssert.notEmpty(tenantInfoSaveDto.getName(), "租户名称不能为空");
        ArgumentAssert.notEmpty(tenantInfoSaveDto.getRequestKey(), "租户聚合初始化必须携带Idempotency-Key");
        if (StringUtils.isEmpty(tenantInfoSaveDto.getTenantId())) {
            String derivedTenantId = "t-" + RequestKeyDeriver.hex(
                    RequestKeyDeriver.derivation("tenant:bootstrap")
                            .requestKey(tenantInfoSaveDto.getRequestKey())
                            .build(),
                    128);
            tenantInfoSaveDto.setTenantId(derivedTenantId);
            return;
        }
        String tenantId = tenantInfoSaveDto.getTenantId().trim().toLowerCase(Locale.ROOT);
        tenantInfoSaveDto.setTenantId(tenantId);
        // 租户标识会拼进交互页 URL，格式约束在建租户入口收敛；运行期不再重复校验。
        ArgumentAssert.isTrue(TenantSlug.isValid(tenantId),
                "租户ID只能由字母或数字开头，且只能包含字母、数字、下划线和短横线，最长64位");
        ArgumentAssert.isTrue(!tenantId.matches("t-[0-9a-f]{32}"), "租户ID占用了系统自动生成命名空间");
        if (tenantInfoRepository.getByTenantId(tenantId) != null) {
            throw new CreationRequestConflictException("tenant", tenantId, "租户ID已存在");
        }
    }

    /**
     * 新增模型转换
     *
     * @param tenantInfoSaveDto 租户信息保存Dto
     * @return TenantInfo
     * @author zhouxinlei
     * @since 2023-04-25
     */
    private TenantInfo convertTenantInfoSaveModel(TenantInfoSaveDTO tenantInfoSaveDto) {
        return TenantInfoConvert.INSTANCE.convertTenantInfo(tenantInfoSaveDto);
    }

    /**
     * 修改租户信息
     *
     * @param tenantInfoUpdateDto 租户信息修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2023-04-25
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(TenantInfoUpdateDTO tenantInfoUpdateDto) {
        updateCheck(tenantInfoUpdateDto);
        TenantInfo tenantInfo = convertUpdateTenantInfoModel(tenantInfoUpdateDto);
        LambdaUpdateWrapper<TenantInfo> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(tenantInfo, lambdaUpdateWrapper);
        boolean updated = tenantInfoRepository.update(tenantInfo, lambdaUpdateWrapper);
        if (updated) {
            tenantAuthPolicyProjectionProvider.evict(tenantInfo.getTenantId());
        }
        return updated;
    }

    /**
     * 更新检查
     *
     * @param tenantInfoUpdateDto 租户信息更新对象
     * @author zhouxinlei
     * @since 2023-04-25
     */
    private void updateCheck(TenantInfoUpdateDTO tenantInfoUpdateDto) {
        ArgumentAssert.notNull(tenantInfoUpdateDto.getId(), "主键不能为空");
        if (StringUtils.isNotEmpty(tenantInfoUpdateDto.getTenantId())) {
            // 与建租户同一规则：租户标识一旦写入就会被交互页 URL 使用。
            ArgumentAssert.isTrue(TenantSlug.isValid(tenantInfoUpdateDto.getTenantId()),
                    "租户ID只能由字母或数字开头，且只能包含字母、数字、下划线和短横线，最长64位");
        }
    }

    /**
     * 构建修改条件
     *
     * @param tenantInfo 租户信息
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2023-04-25
     */
    private void buildUpdateWrapper(TenantInfo tenantInfo, LambdaUpdateWrapper<TenantInfo> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(TenantInfo::getId, tenantInfo.getId());
    }

    /**
     * 修改模型转换
     *
     * @param tenantInfoUpdateDto 租户信息更新对象
     * @return TenantInfo
     * @author zhouxinlei
     * @since 2023-04-25
     */
    public TenantInfo convertUpdateTenantInfoModel(TenantInfoUpdateDTO tenantInfoUpdateDto) {
        ArgumentAssert.notNull(tenantInfoUpdateDto.getId(), "ID不能为空");
        return TenantInfoConvert.INSTANCE.convertTenantInfo(tenantInfoUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2023-04-25
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        TenantInfo tenantInfo = tenantInfoRepository.getById(id);
        ArgumentAssert.notNull(tenantInfo, "租户信息不存在");
        ArgumentAssert.isFalse(StringUtils.equals(tenantInfo.getTenantId(), "master"), "master租户不允许删除");
        return tenantDataDeletionService.deleteByTenantId(tenantInfo.getTenantId());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TenantInfoVO getByTenantId(String tenantId) {
        TenantInfo tenantInfo = tenantInfoRepository.getByTenantId(tenantId);
        return TenantInfoConvert.INSTANCE.convertTenantInfoVo(tenantInfo);
    }
}
