package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.principal.application.convert.SocialProviderConvert;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderVO;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialProviderConfigRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialProviderRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProvider;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.JustAuthSourceAllowlist;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 社交供应商 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 17:23:16
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SocialProviderServiceImpl implements SocialProviderService {

    private final SocialProviderRepository socialProviderRepository;
    private final SocialProviderConfigRepository socialProviderConfigRepository;
    private final JustAuthSourceAllowlist justAuthSourceAllowlist;

    private static final String ADAPTER_TYPE_JUSTAUTH = "justauth";

    /**
     * 校验适配器。
     *
     * @param adapterType   适配器类型参数
     * @param adapterSource 适配器来源参数
     */
    private void validateAdapter(String adapterType, String adapterSource) {
        ArgumentAssert.isTrue(ADAPTER_TYPE_JUSTAUTH.equalsIgnoreCase(adapterType),
                "供应商目录仅支持 JustAuth 适配器");
        ArgumentAssert.isTrue(justAuthSourceAllowlist.isAllowed(adapterSource),
                "adapter_source 必须为受支持的 JustAuth source，禁止上传实现类、包名或自定义端点");
    }

    /**
     * 分页条件查询
     *
     * @param socialProviderDto 社交供应商DTO对象
     * @param page 分页入参
     * @return Page<SocialProviderVO>
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    @Override
    public Page<SocialProviderVO> page(Page<SocialProvider> page, SocialProviderDTO socialProviderDto) {
        queryPageCheck(socialProviderDto);
        SocialProvider socialProvider = convertPageQuerySocialProvider(socialProviderDto);
        QueryWrapper<SocialProvider> queryWrapper = new QueryWrapper<>(socialProvider);
        buildPageQueryWrapper(socialProvider, queryWrapper);
        Page<SocialProvider> socialProviderPage = socialProviderRepository.page(page, queryWrapper);
        return assignment(convertSocialProviderVoPage(socialProviderPage));
    }

    /**
     * 分页条件检查
     *
     * @param socialProviderDto 社交供应商DTO对象
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private void queryPageCheck(SocialProviderDTO socialProviderDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param socialProviderDto 社交供应商DTO对象
     * @return SocialProvider
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private SocialProvider convertPageQuerySocialProvider(SocialProviderDTO socialProviderDto) {
        return SocialProviderConvert.INSTANCE.convertSocialProvider(socialProviderDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param socialProvider 社交供应商
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private void buildPageQueryWrapper(SocialProvider socialProvider, QueryWrapper<SocialProvider> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param socialProviderVoPage 分页显示VO
     * @return Page<SocialProvider>
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private Page<SocialProviderVO> assignment(Page<SocialProviderVO> socialProviderVoPage) {
        socialProviderVoPage.getRecords().forEach(socialProviderVo -> {
        });
        return socialProviderVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<SocialProvider>
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private Page<SocialProviderVO> convertSocialProviderVoPage(Page<SocialProvider> page) {
        return SocialProviderConvert.INSTANCE.convertSocialProviderVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param socialProviderDto 社交供应商DTO对象
     * @return List<SocialProviderVO>
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    @Override
    public List<SocialProviderVO> list(SocialProviderDTO socialProviderDto) {
        queryListCheck(socialProviderDto);
        SocialProvider socialProvider = convertSocialProviderListQuery(socialProviderDto);
        QueryWrapper<SocialProvider> queryWrapper = new QueryWrapper<>(socialProvider);
        buildListQueryWrapper(socialProvider, queryWrapper);
        List<SocialProvider> socialProviderList = socialProviderRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<SocialProviderVO> socialProviderVoList = convertSocialProviderVoList(socialProviderList);
        return assignment(socialProviderVoList);
    }

    /**
     * 集合条件检查
     *
     * @param socialProviderDto 社交供应商DTO对象
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private void queryListCheck(SocialProviderDTO socialProviderDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param socialProviderDto 社交供应商DTO对象
     * @return Page<SocialProvider>
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private SocialProvider convertSocialProviderListQuery(SocialProviderDTO socialProviderDto) {
        return SocialProviderConvert.INSTANCE.convertSocialProvider(socialProviderDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param socialProvider 社交供应商
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private void buildListQueryWrapper(SocialProvider socialProvider, QueryWrapper<SocialProvider> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param socialProviderList 社交供应商列表
     * @return List<SocialProviderVO>
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    public List<SocialProviderVO> convertSocialProviderVoList(List<SocialProvider> socialProviderList) {
        return SocialProviderConvert.INSTANCE.convertSocialProviderVoList(socialProviderList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param socialProviderVoList 社交供应商VO列表
     * @return List<SocialProvider>
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private List<SocialProviderVO> assignment(List<SocialProviderVO> socialProviderVoList) {
        socialProviderVoList.forEach(socialProviderVo -> {
        });
        return socialProviderVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return SocialProviderVO
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    @Override
    public SocialProviderVO getById(Long id) {
        SocialProvider socialProvider = socialProviderRepository.getById(id);
        SocialProviderVO socialProviderVo = convertSocialProviderVo(socialProvider);
        return assignment(socialProviderVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param socialProvider 社交供应商
     * @return SocialProviderVO
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private SocialProviderVO convertSocialProviderVo(SocialProvider socialProvider) {
        return SocialProviderConvert.INSTANCE.convertSocialProviderVo(socialProvider);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param socialProviderVo 社交供应商VO
     * @return SocialProvider
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private SocialProviderVO assignment(SocialProviderVO socialProviderVo) {
        return socialProviderVo;
    }

    /**
     * 新增社交供应商
     *
     * @param socialProviderSaveDto 社交供应商新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(SocialProviderSaveDTO socialProviderSaveDto) {
        saveCheck(socialProviderSaveDto);
        SocialProvider socialProvider = convertSocialProviderSaveModel(socialProviderSaveDto);
        return socialProviderRepository.save(socialProvider);
    }

    /**
     * 保存检查
     *
     * @param socialProviderSaveDto 社交供应商保存Dto
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private void saveCheck(SocialProviderSaveDTO socialProviderSaveDto) {
        validateAdapter(socialProviderSaveDto.getAdapterType(), socialProviderSaveDto.getAdapterSource());
    }

    /**
     * 新增模型转换
     *
     * @param socialProviderSaveDto 社交供应商保存Dto
     * @return SocialProvider
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private SocialProvider convertSocialProviderSaveModel(SocialProviderSaveDTO socialProviderSaveDto) {
        return SocialProviderConvert.INSTANCE.convertSocialProvider(socialProviderSaveDto);
    }

    /**
     * 修改社交供应商
     *
     * @param socialProviderUpdateDto 社交供应商修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(SocialProviderUpdateDTO socialProviderUpdateDto) {
        updateCheck(socialProviderUpdateDto);
        SocialProvider socialProvider = convertUpdateSocialProviderModel(socialProviderUpdateDto);
        LambdaUpdateWrapper<SocialProvider> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(socialProvider, lambdaUpdateWrapper);
        return socialProviderRepository.update(socialProvider, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param socialProviderUpdateDto 社交供应商更新对象
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private void updateCheck(SocialProviderUpdateDTO socialProviderUpdateDto) {
        validateAdapter(socialProviderUpdateDto.getAdapterType(), socialProviderUpdateDto.getAdapterSource());
    }

    /**
     * 构建修改条件
     *
     * @param socialProvider 社交供应商
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private void buildUpdateWrapper(SocialProvider socialProvider, LambdaUpdateWrapper<SocialProvider> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(SocialProvider::getId, socialProvider.getId());
    }

    /**
     * 修改模型转换
     *
     * @param socialProviderUpdateDto 社交供应商更新对象
     * @return SocialProvider
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    public SocialProvider convertUpdateSocialProviderModel(SocialProviderUpdateDTO socialProviderUpdateDto) {
        ArgumentAssert.notNull(socialProviderUpdateDto.getId(), "ID不能为空");
        return SocialProviderConvert.INSTANCE.convertSocialProvider(socialProviderUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        ArgumentAssert.notNull(id, "ID不能为空");
        // 引用保护按全局（跨租户）统计：停用配置同样构成引用，任何租户的接入都不允许直接删除供应商。
        long references = socialProviderConfigRepository.countByProviderIdAcrossTenants(id);
        ArgumentAssert.isTrue(references == 0,
                "该供应商已被租户社交登录配置引用，请先解除接入或停用相关配置后再删除");
        return socialProviderRepository.removeById(id);
    }

}
