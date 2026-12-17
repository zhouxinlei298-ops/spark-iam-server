package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.application.convert.OauthScopeConvert;
import com.github.sparkzxl.oauth.administration.oauth.application.model.OauthScopeDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.OauthScopeSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.OauthScopeUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.OauthScopeVO;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.OauthScopeRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.OauthScope;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.UserTypeEnum;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 全局Scope目录 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 09:58:26
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OauthScopeServiceImpl implements OauthScopeService {

    private final OauthScopeRepository oauthScopeRepository;
    private final com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientScopeRepository applicationClientScopeRepository;
    private final CurrentTenantProvider currentTenantProvider;
    private final AuthenticatedUserContext authenticatedUserContext;

    /**
     * 分页条件查询
     *
     * @param oauthScopeDto 全局Scope目录DTO对象
     * @param page 分页入参
     * @return Page<OauthScopeVO>
     * @author zhouxinlei
     * @since 2026-07-26 09:58:26
     */
    @Override
    public Page<OauthScopeVO> page(Page<OauthScope> page, OauthScopeDTO oauthScopeDto) {
        queryPageCheck(oauthScopeDto);
        OauthScope oauthScope = convertPageQueryOauthScope(oauthScopeDto);
        QueryWrapper<OauthScope> queryWrapper = new QueryWrapper<>(oauthScope);
        buildPageQueryWrapper(oauthScope, queryWrapper);
        applyTenantScopeFilter(queryWrapper);
        Page<OauthScope> oauthScopePage = oauthScopeRepository.page(page, queryWrapper);
        return assignment(convertOauthScopeVoPage(oauthScopePage));
    }

    /**
     * 分页条件检查
     *
     * @param oauthScopeDto 全局Scope目录DTO对象
     * @author zhouxinlei
     * @since 2026-07-26 09:58:26
     */
    private void queryPageCheck(OauthScopeDTO oauthScopeDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param oauthScopeDto 全局Scope目录DTO对象
     * @return OauthScope
     * @author zhouxinlei
     * @since 2026-07-26 09:58:26
     */
    private OauthScope convertPageQueryOauthScope(OauthScopeDTO oauthScopeDto) {
        return OauthScopeConvert.INSTANCE.convertOauthScope(oauthScopeDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param oauthScope 全局Scope目录
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2026-07-26 09:58:26
     */
    private void buildPageQueryWrapper(OauthScope oauthScope, QueryWrapper<OauthScope> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param oauthScopeVoPage 分页显示VO
     * @return Page<OauthScope>
     * @author zhouxinlei
     * @since 2026-07-26 09:58:26
     */
    private Page<OauthScopeVO> assignment(Page<OauthScopeVO> oauthScopeVoPage) {
        oauthScopeVoPage.getRecords().forEach(oauthScopeVo -> {
        });
        return oauthScopeVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<OauthScope>
     * @author zhouxinlei
     * @since 2026-07-26 09:58:26
     */
    private Page<OauthScopeVO> convertOauthScopeVoPage(Page<OauthScope> page) {
        return OauthScopeConvert.INSTANCE.convertOauthScopeVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param oauthScopeDto 全局Scope目录DTO对象
     * @return List<OauthScopeVO>
     * @author zhouxinlei
     * @since 2026-07-26 09:58:26
     */
    @Override
    public List<OauthScopeVO> list(OauthScopeDTO oauthScopeDto) {
        queryListCheck(oauthScopeDto);
        OauthScope oauthScope = convertOauthScopeListQuery(oauthScopeDto);
        QueryWrapper<OauthScope> queryWrapper = new QueryWrapper<>(oauthScope);
        buildListQueryWrapper(oauthScope, queryWrapper);
        applyTenantScopeFilter(queryWrapper);
        List<OauthScope> oauthScopeList = oauthScopeRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<OauthScopeVO> oauthScopeVoList = convertOauthScopeVoList(oauthScopeList);
        return assignment(oauthScopeVoList);
    }

    /**
     * 集合条件检查
     *
     * @param oauthScopeDto 全局Scope目录DTO对象
     * @author zhouxinlei
     * @since 2026-07-26 09:58:26
     */
    private void queryListCheck(OauthScopeDTO oauthScopeDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param oauthScopeDto 全局Scope目录DTO对象
     * @return Page<OauthScope>
     * @author zhouxinlei
     * @since 2026-07-26 09:58:26
     */
    private OauthScope convertOauthScopeListQuery(OauthScopeDTO oauthScopeDto) {
        return OauthScopeConvert.INSTANCE.convertOauthScope(oauthScopeDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param oauthScope 全局Scope目录
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2026-07-26 09:58:26
     */
    private void buildListQueryWrapper(OauthScope oauthScope, QueryWrapper<OauthScope> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param oauthScopeList 全局Scope目录列表
     * @return List<OauthScopeVO>
     * @author zhouxinlei
     * @since 2026-07-26 09:58:26
     */
    public List<OauthScopeVO> convertOauthScopeVoList(List<OauthScope> oauthScopeList) {
        return OauthScopeConvert.INSTANCE.convertOauthScopeVoList(oauthScopeList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param oauthScopeVoList 全局Scope目录VO列表
     * @return List<OauthScope>
     * @author zhouxinlei
     * @since 2026-07-26 09:58:26
     */
    private List<OauthScopeVO> assignment(List<OauthScopeVO> oauthScopeVoList) {
        oauthScopeVoList.forEach(oauthScopeVo -> {
        });
        return oauthScopeVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return OauthScopeVO
     * @author zhouxinlei
     * @since 2026-07-26 09:58:26
     */
    @Override
    public OauthScopeVO getById(Long id) {
        OauthScope oauthScope = oauthScopeRepository.getById(id);
        assertTenantCanReadScope(oauthScope);
        OauthScopeVO oauthScopeVo = convertOauthScopeVo(oauthScope);
        return assignment(oauthScopeVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param oauthScope 全局Scope目录
     * @return OauthScopeVO
     * @author zhouxinlei
     * @since 2026-07-26 09:58:26
     */
    private OauthScopeVO convertOauthScopeVo(OauthScope oauthScope) {
        return OauthScopeConvert.INSTANCE.convertOauthScopeVo(oauthScope);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param oauthScopeVo 全局Scope目录VO
     * @return OauthScope
     * @author zhouxinlei
     * @since 2026-07-26 09:58:26
     */
    private OauthScopeVO assignment(OauthScopeVO oauthScopeVo) {
        return oauthScopeVo;
    }

    /**
     * 新增全局Scope目录
     *
     * @param oauthScopeSaveDto 全局Scope目录新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-26 09:58:26
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(OauthScopeSaveDTO oauthScopeSaveDto) {
        requirePlatformAdmin();
        saveCheck(oauthScopeSaveDto);
        OauthScope oauthScope = convertOauthScopeSaveModel(oauthScopeSaveDto);
        return oauthScopeRepository.save(oauthScope);
    }

    /**
     * 保存检查
     *
     * @param oauthScopeSaveDto 全局Scope目录保存Dto
     * @author zhouxinlei
     * @since 2026-07-26 09:58:26
     */
    private void saveCheck(OauthScopeSaveDTO oauthScopeSaveDto) {
        ArgumentAssert.notBlank(oauthScopeSaveDto.getScopeCode(), "Scope编码不能为空");
        ArgumentAssert.notBlank(oauthScopeSaveDto.getScopeName(), "Scope名称不能为空");
        ArgumentAssert.isTrue("CUSTOM".equalsIgnoreCase(oauthScopeSaveDto.getScopeType()),
                "仅允许创建CUSTOM类型Scope");
        ArgumentAssert.isTrue(!Boolean.TRUE.equals(oauthScopeSaveDto.getIsSystemLocked()),
                "系统锁定Scope只能通过版本化SQL迁移创建");
        oauthScopeSaveDto.setScopeCode(oauthScopeSaveDto.getScopeCode().trim());
        oauthScopeSaveDto.setScopeName(oauthScopeSaveDto.getScopeName().trim());
        oauthScopeSaveDto.setScopeType("CUSTOM");
        if (oauthScopeSaveDto.getStatus() == null) {
            oauthScopeSaveDto.setStatus(Boolean.TRUE);
        }
        oauthScopeSaveDto.setIsSystemLocked(Boolean.FALSE);
    }

    /**
     * 新增模型转换
     *
     * @param oauthScopeSaveDto 全局Scope目录保存Dto
     * @return OauthScope
     * @author zhouxinlei
     * @since 2026-07-26 09:58:26
     */
    private OauthScope convertOauthScopeSaveModel(OauthScopeSaveDTO oauthScopeSaveDto) {
        return OauthScopeConvert.INSTANCE.convertOauthScope(oauthScopeSaveDto);
    }

    /**
     * 修改全局Scope目录
     *
     * @param oauthScopeUpdateDto 全局Scope目录修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-26 09:58:26
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(OauthScopeUpdateDTO oauthScopeUpdateDto) {
        requirePlatformAdmin();
        updateCheck(oauthScopeUpdateDto);
        OauthScope oauthScope = convertUpdateOauthScopeModel(oauthScopeUpdateDto);
        LambdaUpdateWrapper<OauthScope> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(oauthScope, lambdaUpdateWrapper);
        return oauthScopeRepository.update(oauthScope, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param oauthScopeUpdateDto 全局Scope目录更新对象
     * @author zhouxinlei
     * @since 2026-07-26 09:58:26
     */
    private void updateCheck(OauthScopeUpdateDTO oauthScopeUpdateDto) {
        ArgumentAssert.notNull(oauthScopeUpdateDto.getId(), "ID不能为空");
        OauthScope existing = oauthScopeRepository.getById(oauthScopeUpdateDto.getId());
        ArgumentAssert.notNull(existing, "Scope不存在");
        ArgumentAssert.isTrue(!Boolean.TRUE.equals(existing.getIsSystemLocked()), "系统锁定Scope不可修改");
        ArgumentAssert.isTrue(StringUtils.isBlank(oauthScopeUpdateDto.getScopeCode())
                        || StringUtils.equals(existing.getScopeCode(), oauthScopeUpdateDto.getScopeCode().trim()),
                "Scope编码创建后不可修改");
        ArgumentAssert.isTrue(StringUtils.isBlank(oauthScopeUpdateDto.getScopeType())
                        || "CUSTOM".equalsIgnoreCase(oauthScopeUpdateDto.getScopeType()),
                "仅允许CUSTOM类型Scope");
        ArgumentAssert.isTrue(!Boolean.TRUE.equals(oauthScopeUpdateDto.getIsSystemLocked()), "不可锁定自定义Scope");
        oauthScopeUpdateDto.setScopeCode(existing.getScopeCode());
        oauthScopeUpdateDto.setScopeType("CUSTOM");
        oauthScopeUpdateDto.setIsSystemLocked(Boolean.FALSE);
    }

    /**
     * 构建修改条件
     *
     * @param oauthScope 全局Scope目录
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2026-07-26 09:58:26
     */
    private void buildUpdateWrapper(OauthScope oauthScope, LambdaUpdateWrapper<OauthScope> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(OauthScope::getId, oauthScope.getId());
    }

    /**
     * 修改模型转换
     *
     * @param oauthScopeUpdateDto 全局Scope目录更新对象
     * @return OauthScope
     * @author zhouxinlei
     * @since 2026-07-26 09:58:26
     */
    public OauthScope convertUpdateOauthScopeModel(OauthScopeUpdateDTO oauthScopeUpdateDto) {
        ArgumentAssert.notNull(oauthScopeUpdateDto.getId(), "ID不能为空");
        return OauthScopeConvert.INSTANCE.convertOauthScope(oauthScopeUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-26 09:58:26
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        requirePlatformAdmin();
        OauthScope existing = oauthScopeRepository.getById(id);
        ArgumentAssert.notNull(existing, "Scope不存在");
        ArgumentAssert.isTrue(!Boolean.TRUE.equals(existing.getIsSystemLocked()), "系统锁定Scope不可删除");
        return oauthScopeRepository.removeById(id);
    }

    /**
     * require平台管理。
     *
     */
    private void requirePlatformAdmin() {
        ArgumentAssert.isTrue(isPlatformAdmin(), "全局Scope写操作仅限平台管理员");
    }

    /**
     * 平台管理员：身份租户为 master 且受信 userType=master。
     *
     * <p>管理员租户用户切换工作租户后，工作租户（currentTenantId）可能非空，因此不能用工作租户为空
     * 来判定平台管理员；管理员目录读取与写入都按同一身份判定。</p>
     *
     * @return 当前上下文是否平台管理员
     */
    private boolean isPlatformAdmin() {
        return UserTypeEnum.MASTER.getCode().equals(authenticatedUserContext.currentUserType())
                && UserTypeEnum.isMasterTenant(currentTenantProvider.currentActorTenantId());
    }

    /**
     * 应用租户作用域过滤器。
     *
     * @param queryWrapper 查询Wrapper参数
     */
    private void applyTenantScopeFilter(QueryWrapper<OauthScope> queryWrapper) {
        String tenantId = currentTenantProvider.currentTenantId();
        if (StringUtils.isBlank(tenantId) || isPlatformAdmin()) {
            return;
        }
        Set<String> scopeCodes = applicationClientScopeRepository.listDistinctScopeCodesByTenantId(tenantId);
        if (scopeCodes.isEmpty()) {
            queryWrapper.in("scope_code", java.util.Collections.singleton("__none__"));
            return;
        }
        queryWrapper.in("scope_code", scopeCodes);
    }

    /**
     * 断言租户Can读取作用域。
     *
     * @param oauthScope OAuth作用域参数
     */
    private void assertTenantCanReadScope(OauthScope oauthScope) {
        if (oauthScope == null || isPlatformAdmin()) {
            return;
        }
        String tenantId = currentTenantProvider.currentTenantId();
        if (StringUtils.isBlank(tenantId)) {
            return;
        }
        Set<String> scopeCodes = applicationClientScopeRepository.listDistinctScopeCodesByTenantId(tenantId);
        ArgumentAssert.isTrue(scopeCodes.contains(oauthScope.getScopeCode()), "无权查看该Scope");
    }
}
