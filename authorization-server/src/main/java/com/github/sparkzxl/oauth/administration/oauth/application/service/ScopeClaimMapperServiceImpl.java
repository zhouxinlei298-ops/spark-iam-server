package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.application.convert.ScopeClaimMapperConvert;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ScopeClaimMapperDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ScopeClaimMapperSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ScopeClaimMapperUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ScopeClaimMapperVO;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ScopeClaimMapperService;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.OauthScopeRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ScopeClaimMapperRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.OauthScope;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ScopeClaimMapper;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * Scope扩展声明映射器 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:01:24
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ScopeClaimMapperServiceImpl implements ScopeClaimMapperService {

    private final ScopeClaimMapperRepository scopeClaimMapperRepository;
    private final OauthScopeRepository oauthScopeRepository;

    /**
     * 分页条件查询
     *
     * @param scopeClaimMapperDto Scope扩展声明映射器DTO对象
     * @param page 分页入参
     * @return Page<ScopeClaimMapperVO>
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    @Override
    public Page<ScopeClaimMapperVO> page(Page<ScopeClaimMapper> page, ScopeClaimMapperDTO scopeClaimMapperDto) {
        queryPageCheck(scopeClaimMapperDto);
        ScopeClaimMapper scopeClaimMapper = convertPageQueryScopeClaimMapper(scopeClaimMapperDto);
        QueryWrapper<ScopeClaimMapper> queryWrapper = new QueryWrapper<>(scopeClaimMapper);
        buildPageQueryWrapper(scopeClaimMapper, queryWrapper);
        Page<ScopeClaimMapper> scopeClaimMapperPage = scopeClaimMapperRepository.page(page, queryWrapper);
        return assignment(convertScopeClaimMapperVoPage(scopeClaimMapperPage));
    }

    /**
     * 分页条件检查
     *
     * @param scopeClaimMapperDto Scope扩展声明映射器DTO对象
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private void queryPageCheck(ScopeClaimMapperDTO scopeClaimMapperDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param scopeClaimMapperDto Scope扩展声明映射器DTO对象
     * @return ScopeClaimMapper
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private ScopeClaimMapper convertPageQueryScopeClaimMapper(ScopeClaimMapperDTO scopeClaimMapperDto) {
        return ScopeClaimMapperConvert.INSTANCE.convertScopeClaimMapper(scopeClaimMapperDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param scopeClaimMapper Scope扩展声明映射器
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private void buildPageQueryWrapper(ScopeClaimMapper scopeClaimMapper, QueryWrapper<ScopeClaimMapper> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param scopeClaimMapperVoPage 分页显示VO
     * @return Page<ScopeClaimMapper>
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private Page<ScopeClaimMapperVO> assignment(Page<ScopeClaimMapperVO> scopeClaimMapperVoPage) {
        scopeClaimMapperVoPage.getRecords().forEach(scopeClaimMapperVo -> {
        });
        return scopeClaimMapperVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<ScopeClaimMapper>
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private Page<ScopeClaimMapperVO> convertScopeClaimMapperVoPage(Page<ScopeClaimMapper> page) {
        return ScopeClaimMapperConvert.INSTANCE.convertScopeClaimMapperVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param scopeClaimMapperDto Scope扩展声明映射器DTO对象
     * @return List<ScopeClaimMapperVO>
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    @Override
    public List<ScopeClaimMapperVO> list(ScopeClaimMapperDTO scopeClaimMapperDto) {
        queryListCheck(scopeClaimMapperDto);
        ScopeClaimMapper scopeClaimMapper = convertScopeClaimMapperListQuery(scopeClaimMapperDto);
        QueryWrapper<ScopeClaimMapper> queryWrapper = new QueryWrapper<>(scopeClaimMapper);
        buildListQueryWrapper(scopeClaimMapper, queryWrapper);
        List<ScopeClaimMapper> scopeClaimMapperList = scopeClaimMapperRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<ScopeClaimMapperVO> scopeClaimMapperVoList = convertScopeClaimMapperVoList(scopeClaimMapperList);
        return assignment(scopeClaimMapperVoList);
    }

    /**
     * 集合条件检查
     *
     * @param scopeClaimMapperDto Scope扩展声明映射器DTO对象
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private void queryListCheck(ScopeClaimMapperDTO scopeClaimMapperDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param scopeClaimMapperDto Scope扩展声明映射器DTO对象
     * @return Page<ScopeClaimMapper>
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private ScopeClaimMapper convertScopeClaimMapperListQuery(ScopeClaimMapperDTO scopeClaimMapperDto) {
        return ScopeClaimMapperConvert.INSTANCE.convertScopeClaimMapper(scopeClaimMapperDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param scopeClaimMapper Scope扩展声明映射器
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private void buildListQueryWrapper(ScopeClaimMapper scopeClaimMapper, QueryWrapper<ScopeClaimMapper> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param scopeClaimMapperList Scope扩展声明映射器列表
     * @return List<ScopeClaimMapperVO>
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    public List<ScopeClaimMapperVO> convertScopeClaimMapperVoList(List<ScopeClaimMapper> scopeClaimMapperList) {
        return ScopeClaimMapperConvert.INSTANCE.convertScopeClaimMapperVoList(scopeClaimMapperList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param scopeClaimMapperVoList Scope扩展声明映射器VO列表
     * @return List<ScopeClaimMapper>
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private List<ScopeClaimMapperVO> assignment(List<ScopeClaimMapperVO> scopeClaimMapperVoList) {
        scopeClaimMapperVoList.forEach(scopeClaimMapperVo -> {
        });
        return scopeClaimMapperVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return ScopeClaimMapperVO
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    @Override
    public ScopeClaimMapperVO getById(Long id) {
        ScopeClaimMapper scopeClaimMapper = scopeClaimMapperRepository.getById(id);
        ScopeClaimMapperVO scopeClaimMapperVo = convertScopeClaimMapperVo(scopeClaimMapper);
        return assignment(scopeClaimMapperVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param scopeClaimMapper Scope扩展声明映射器
     * @return ScopeClaimMapperVO
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private ScopeClaimMapperVO convertScopeClaimMapperVo(ScopeClaimMapper scopeClaimMapper) {
        return ScopeClaimMapperConvert.INSTANCE.convertScopeClaimMapperVo(scopeClaimMapper);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param scopeClaimMapperVo Scope扩展声明映射器VO
     * @return ScopeClaimMapper
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private ScopeClaimMapperVO assignment(ScopeClaimMapperVO scopeClaimMapperVo) {
        return scopeClaimMapperVo;
    }

    /**
     * 新增Scope扩展声明映射器
     *
     * @param scopeClaimMapperSaveDto Scope扩展声明映射器新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(ScopeClaimMapperSaveDTO scopeClaimMapperSaveDto) {
        saveCheck(scopeClaimMapperSaveDto);
        ScopeClaimMapper scopeClaimMapper = convertScopeClaimMapperSaveModel(scopeClaimMapperSaveDto);
        return scopeClaimMapperRepository.save(scopeClaimMapper);
    }

    /**
     * 保存检查
     *
     * @param scopeClaimMapperSaveDto Scope扩展声明映射器保存Dto
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private void saveCheck(ScopeClaimMapperSaveDTO scopeClaimMapperSaveDto) {
        validateMapper(scopeClaimMapperSaveDto.getScopeCode(), scopeClaimMapperSaveDto.getClaimName(),
                scopeClaimMapperSaveDto.getSourceType(), scopeClaimMapperSaveDto.getTokenTargets());
        ArgumentAssert.isTrue(!Boolean.TRUE.equals(scopeClaimMapperSaveDto.getIsSystemLocked()),
                "系统锁定声明映射只能通过版本化SQL迁移创建");
        scopeClaimMapperSaveDto.setIsSystemLocked(Boolean.FALSE);
        if (scopeClaimMapperSaveDto.getEnabled() == null) {
            scopeClaimMapperSaveDto.setEnabled(Boolean.TRUE);
        }
    }

    /**
     * 新增模型转换
     *
     * @param scopeClaimMapperSaveDto Scope扩展声明映射器保存Dto
     * @return ScopeClaimMapper
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private ScopeClaimMapper convertScopeClaimMapperSaveModel(ScopeClaimMapperSaveDTO scopeClaimMapperSaveDto) {
        return ScopeClaimMapperConvert.INSTANCE.convertScopeClaimMapper(scopeClaimMapperSaveDto);
    }

    /**
     * 修改Scope扩展声明映射器
     *
     * @param scopeClaimMapperUpdateDto Scope扩展声明映射器修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(ScopeClaimMapperUpdateDTO scopeClaimMapperUpdateDto) {
        updateCheck(scopeClaimMapperUpdateDto);
        ScopeClaimMapper scopeClaimMapper = convertUpdateScopeClaimMapperModel(scopeClaimMapperUpdateDto);
        LambdaUpdateWrapper<ScopeClaimMapper> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(scopeClaimMapper, lambdaUpdateWrapper);
        return scopeClaimMapperRepository.update(scopeClaimMapper, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param scopeClaimMapperUpdateDto Scope扩展声明映射器更新对象
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private void updateCheck(ScopeClaimMapperUpdateDTO scopeClaimMapperUpdateDto) {
        ArgumentAssert.notNull(scopeClaimMapperUpdateDto.getId(), "ID不能为空");
        ScopeClaimMapper existing = scopeClaimMapperRepository.getById(scopeClaimMapperUpdateDto.getId());
        ArgumentAssert.notNull(existing, "声明映射不存在");
        ArgumentAssert.isTrue(!Boolean.TRUE.equals(existing.getIsSystemLocked()), "系统锁定声明映射不可修改");
        String scopeCode = StringUtils.defaultIfBlank(scopeClaimMapperUpdateDto.getScopeCode(), existing.getScopeCode());
        validateMapper(scopeCode, scopeClaimMapperUpdateDto.getClaimName(), scopeClaimMapperUpdateDto.getSourceType(),
                scopeClaimMapperUpdateDto.getTokenTargets());
        ArgumentAssert.isTrue(StringUtils.equals(existing.getScopeCode(), scopeCode), "声明映射所属Scope不可修改");
        scopeClaimMapperUpdateDto.setScopeCode(existing.getScopeCode());
        scopeClaimMapperUpdateDto.setIsSystemLocked(Boolean.FALSE);
    }

    /**
     * 构建修改条件
     *
     * @param scopeClaimMapper Scope扩展声明映射器
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    private void buildUpdateWrapper(ScopeClaimMapper scopeClaimMapper, LambdaUpdateWrapper<ScopeClaimMapper> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(ScopeClaimMapper::getId, scopeClaimMapper.getId());
    }

    /**
     * 修改模型转换
     *
     * @param scopeClaimMapperUpdateDto Scope扩展声明映射器更新对象
     * @return ScopeClaimMapper
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    public ScopeClaimMapper convertUpdateScopeClaimMapperModel(ScopeClaimMapperUpdateDTO scopeClaimMapperUpdateDto) {
        ArgumentAssert.notNull(scopeClaimMapperUpdateDto.getId(), "ID不能为空");
        return ScopeClaimMapperConvert.INSTANCE.convertScopeClaimMapper(scopeClaimMapperUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-26 10:01:24
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        ScopeClaimMapper existing = scopeClaimMapperRepository.getById(id);
        ArgumentAssert.notNull(existing, "声明映射不存在");
        ArgumentAssert.isTrue(!Boolean.TRUE.equals(existing.getIsSystemLocked()), "系统锁定声明映射不可删除");
        return scopeClaimMapperRepository.removeById(id);
    }

    private void validateMapper(String scopeCode, String claimName, String sourceType, String tokenTargets) {
        ArgumentAssert.notBlank(scopeCode, "Scope编码不能为空");
        ArgumentAssert.notBlank(claimName, "声明名称不能为空");
        OauthScope scope = oauthScopeRepository.listByScopeCodes(Collections.singletonList(scopeCode.trim())).stream()
                .findFirst().orElse(null);
        ArgumentAssert.isTrue(scope != null && Boolean.TRUE.equals(scope.getStatus()), "Scope不存在或已停用");
        Set<String> allowedSources = new HashSet<>(Arrays.asList("USER_ATTRIBUTE", "USER_PROPERTY", "STATIC"));
        ArgumentAssert.isTrue(allowedSources.contains(StringUtils.upperCase(sourceType)), "不支持的声明来源类型");
        ArgumentAssert.notBlank(tokenTargets, "声明目标不能为空");
        Set<String> allowedTargets = new HashSet<>(Arrays.asList("USERINFO", "ID_TOKEN", "ACCESS_TOKEN", "INTROSPECTION"));
        for (String target : StringUtils.split(tokenTargets, ',')) {
            ArgumentAssert.isTrue(allowedTargets.contains(StringUtils.upperCase(StringUtils.trim(target))), "不支持的声明目标");
        }
    }
}
