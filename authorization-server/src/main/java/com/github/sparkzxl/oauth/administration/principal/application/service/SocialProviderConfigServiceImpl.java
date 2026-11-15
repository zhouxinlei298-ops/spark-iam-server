package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.principal.application.convert.SocialProviderConfigConvert;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderConfigDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderConfigSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderConfigUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderConfigVO;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialProviderConfigRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialProviderSecretAuditRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProviderConfig;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProviderSecretAudit;
import com.github.sparkzxl.oauth.iam.authorization.application.service.SocialCallbackUriFactory;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 社交供应商配置 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 17:23:16
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SocialProviderConfigServiceImpl implements SocialProviderConfigService {

    private final SocialProviderConfigRepository socialProviderConfigRepository;
    private final SocialProviderSecretAuditRepository socialProviderSecretAuditRepository;
    private final SocialCallbackUriFactory socialCallbackUriFactory;

    /**
     * 分页条件查询
     *
     * @param socialProviderConfigDto 社交供应商配置DTO对象
     * @param page 分页入参
     * @return Page<SocialProviderConfigVO>
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    @Override
    public Page<SocialProviderConfigVO> page(Page<SocialProviderConfig> page, SocialProviderConfigDTO socialProviderConfigDto) {
        queryPageCheck(socialProviderConfigDto);
        SocialProviderConfig socialProviderConfig = convertPageQuerySocialProviderConfig(socialProviderConfigDto);
        QueryWrapper<SocialProviderConfig> queryWrapper = new QueryWrapper<>(socialProviderConfig);
        buildPageQueryWrapper(socialProviderConfig, queryWrapper);
        Page<SocialProviderConfig> socialProviderConfigPage = socialProviderConfigRepository.page(page, queryWrapper);
        return assignment(convertSocialProviderConfigVoPage(socialProviderConfigPage));
    }

    /**
     * 分页条件检查
     *
     * @param socialProviderConfigDto 社交供应商配置DTO对象
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private void queryPageCheck(SocialProviderConfigDTO socialProviderConfigDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param socialProviderConfigDto 社交供应商配置DTO对象
     * @return SocialProviderConfig
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private SocialProviderConfig convertPageQuerySocialProviderConfig(SocialProviderConfigDTO socialProviderConfigDto) {
        return SocialProviderConfigConvert.INSTANCE.convertSocialProviderConfig(socialProviderConfigDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param socialProviderConfig 社交供应商配置
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private void buildPageQueryWrapper(SocialProviderConfig socialProviderConfig, QueryWrapper<SocialProviderConfig> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param socialProviderConfigVoPage 分页显示VO
     * @return Page<SocialProviderConfig>
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private Page<SocialProviderConfigVO> assignment(Page<SocialProviderConfigVO> socialProviderConfigVoPage) {
        socialProviderConfigVoPage.getRecords().forEach(socialProviderConfigVo -> {
            assignSecretStatus(socialProviderConfigVo);
        });
        return socialProviderConfigVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<SocialProviderConfig>
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private Page<SocialProviderConfigVO> convertSocialProviderConfigVoPage(Page<SocialProviderConfig> page) {
        return SocialProviderConfigConvert.INSTANCE.convertSocialProviderConfigVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param socialProviderConfigDto 社交供应商配置DTO对象
     * @return List<SocialProviderConfigVO>
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    @Override
    public List<SocialProviderConfigVO> list(SocialProviderConfigDTO socialProviderConfigDto) {
        queryListCheck(socialProviderConfigDto);
        SocialProviderConfig socialProviderConfig = convertSocialProviderConfigListQuery(socialProviderConfigDto);
        QueryWrapper<SocialProviderConfig> queryWrapper = new QueryWrapper<>(socialProviderConfig);
        buildListQueryWrapper(socialProviderConfig, queryWrapper);
        List<SocialProviderConfig> socialProviderConfigList = socialProviderConfigRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<SocialProviderConfigVO> socialProviderConfigVoList = convertSocialProviderConfigVoList(socialProviderConfigList);
        return assignment(socialProviderConfigVoList);
    }

    /**
     * 集合条件检查
     *
     * @param socialProviderConfigDto 社交供应商配置DTO对象
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private void queryListCheck(SocialProviderConfigDTO socialProviderConfigDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param socialProviderConfigDto 社交供应商配置DTO对象
     * @return Page<SocialProviderConfig>
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private SocialProviderConfig convertSocialProviderConfigListQuery(SocialProviderConfigDTO socialProviderConfigDto) {
        return SocialProviderConfigConvert.INSTANCE.convertSocialProviderConfig(socialProviderConfigDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param socialProviderConfig 社交供应商配置
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private void buildListQueryWrapper(SocialProviderConfig socialProviderConfig, QueryWrapper<SocialProviderConfig> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param socialProviderConfigList 社交供应商配置列表
     * @return List<SocialProviderConfigVO>
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    public List<SocialProviderConfigVO> convertSocialProviderConfigVoList(List<SocialProviderConfig> socialProviderConfigList) {
        return SocialProviderConfigConvert.INSTANCE.convertSocialProviderConfigVoList(socialProviderConfigList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param socialProviderConfigVoList 社交供应商配置VO列表
     * @return List<SocialProviderConfig>
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private List<SocialProviderConfigVO> assignment(List<SocialProviderConfigVO> socialProviderConfigVoList) {
        socialProviderConfigVoList.forEach(socialProviderConfigVo -> {
            assignSecretStatus(socialProviderConfigVo);
        });
        return socialProviderConfigVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return SocialProviderConfigVO
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    @Override
    public SocialProviderConfigVO getById(Long id) {
        SocialProviderConfig socialProviderConfig = socialProviderConfigRepository.getById(id);
        SocialProviderConfigVO socialProviderConfigVo = convertSocialProviderConfigVo(socialProviderConfig);
        return assignment(socialProviderConfigVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param socialProviderConfig 社交供应商配置
     * @return SocialProviderConfigVO
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private SocialProviderConfigVO convertSocialProviderConfigVo(SocialProviderConfig socialProviderConfig) {
        return SocialProviderConfigConvert.INSTANCE.convertSocialProviderConfigVo(socialProviderConfig);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param socialProviderConfigVo 社交供应商配置VO
     * @return SocialProviderConfig
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private SocialProviderConfigVO assignment(SocialProviderConfigVO socialProviderConfigVo) {
        assignSecretStatus(socialProviderConfigVo);
        assignSecretMetadata(socialProviderConfigVo);
        return socialProviderConfigVo;
    }

    private void assignSecretStatus(SocialProviderConfigVO socialProviderConfigVo) {
        socialProviderConfigVo.setHasSecret("READY".equals(socialProviderConfigVo.getSecretState()));
        socialProviderConfigVo.setCallbackUri(socialCallbackUriFactory.interactionCallbackUri());
    }

    private void assignSecretMetadata(SocialProviderConfigVO socialProviderConfigVo) {
        if (!Boolean.TRUE.equals(socialProviderConfigVo.getHasSecret()) || socialProviderConfigVo.getId() == null) {
            return;
        }
        LambdaQueryWrapper<SocialProviderSecretAudit> query = new LambdaQueryWrapper<SocialProviderSecretAudit>()
                .eq(SocialProviderSecretAudit::getProviderConfigId, socialProviderConfigVo.getId())
                .orderByDesc(SocialProviderSecretAudit::getCreatedAt);
        long version = socialProviderSecretAuditRepository.count(query);
        if (version == 0) {
            return;
        }
        SocialProviderSecretAudit latestAudit = socialProviderSecretAuditRepository.getOne(query, false);
        socialProviderConfigVo.setSecretVersion(version);
        if (latestAudit != null) {
            socialProviderConfigVo.setSecretUpdatedAt(latestAudit.getCreatedAt());
        }
    }

    /**
     * 新增社交供应商配置
     *
     * @param socialProviderConfigSaveDto 社交供应商配置新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(SocialProviderConfigSaveDTO socialProviderConfigSaveDto) {
        saveCheck(socialProviderConfigSaveDto);
        SocialProviderConfig socialProviderConfig = convertSocialProviderConfigSaveModel(socialProviderConfigSaveDto);
        long id = IdWorker.getId();
        socialProviderConfig.setId(id);
        socialProviderConfig.setPublicId("spc_" + id);
        socialProviderConfig.setSecretState("PENDING_IMPORT");
        socialProviderConfig.setStatus(Boolean.FALSE);
        return socialProviderConfigRepository.save(socialProviderConfig);
    }

    /**
     * 保存检查
     *
     * @param socialProviderConfigSaveDto 社交供应商配置保存Dto
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private void saveCheck(SocialProviderConfigSaveDTO socialProviderConfigSaveDto) {

    }

    /**
     * 新增模型转换
     *
     * @param socialProviderConfigSaveDto 社交供应商配置保存Dto
     * @return SocialProviderConfig
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private SocialProviderConfig convertSocialProviderConfigSaveModel(SocialProviderConfigSaveDTO socialProviderConfigSaveDto) {
        return SocialProviderConfigConvert.INSTANCE.convertSocialProviderConfig(socialProviderConfigSaveDto);
    }

    /**
     * 修改社交供应商配置
     *
     * @param socialProviderConfigUpdateDto 社交供应商配置修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(SocialProviderConfigUpdateDTO socialProviderConfigUpdateDto) {
        updateCheck(socialProviderConfigUpdateDto);
        SocialProviderConfig socialProviderConfig = convertUpdateSocialProviderConfigModel(socialProviderConfigUpdateDto);
        LambdaUpdateWrapper<SocialProviderConfig> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(socialProviderConfig, lambdaUpdateWrapper);
        return socialProviderConfigRepository.update(socialProviderConfig, lambdaUpdateWrapper);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateStatus(Long id, boolean enabled) {
        ArgumentAssert.notNull(id, "ID不能为空");
        SocialProviderConfig configuration = socialProviderConfigRepository.getById(id);
        ArgumentAssert.notNull(configuration, "社交供应商配置不存在");
        if (enabled) {
            ArgumentAssert.isTrue("READY".equals(configuration.getSecretState()), "请先写入客户端密钥");
        }
        return socialProviderConfigRepository.update(new SocialProviderConfig().setStatus(enabled),
                new LambdaUpdateWrapper<SocialProviderConfig>().eq(SocialProviderConfig::getId, id));
    }

    /**
     * 更新检查
     *
     * @param socialProviderConfigUpdateDto 社交供应商配置更新对象
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private void updateCheck(SocialProviderConfigUpdateDTO socialProviderConfigUpdateDto) {

    }

    /**
     * 构建修改条件
     *
     * @param socialProviderConfig 社交供应商配置
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    private void buildUpdateWrapper(SocialProviderConfig socialProviderConfig, LambdaUpdateWrapper<SocialProviderConfig> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(SocialProviderConfig::getId, socialProviderConfig.getId());
    }

    /**
     * 修改模型转换
     *
     * @param socialProviderConfigUpdateDto 社交供应商配置更新对象
     * @return SocialProviderConfig
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    public SocialProviderConfig convertUpdateSocialProviderConfigModel(SocialProviderConfigUpdateDTO socialProviderConfigUpdateDto) {
        ArgumentAssert.notNull(socialProviderConfigUpdateDto.getId(), "ID不能为空");
        return SocialProviderConfigConvert.INSTANCE.convertSocialProviderConfig(socialProviderConfigUpdateDto);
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
        return socialProviderConfigRepository.removeById(id);
    }

    /**
     * Excel导入
     *
     * @param multipartFile 文件
     * @return Integer
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    @Override
    public Integer importExcel(MultipartFile multipartFile) {
        return 0;
    }

    /**
     * Excel导出
     *
     * @param socialProviderConfigDto 社交供应商配置导出DTO
     * @param response                http response
     * @author zhouxinlei
     * @since 2026-07-18 17:23:16
     */
    @Override
    public void exportData(SocialProviderConfigDTO socialProviderConfigDto, HttpServletResponse response) {

    }
}
