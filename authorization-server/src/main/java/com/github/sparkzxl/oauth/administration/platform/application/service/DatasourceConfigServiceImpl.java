package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.convert.DatasourceConfigConvert;
import com.github.sparkzxl.oauth.administration.platform.application.model.DatasourceConfigDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DatasourceConfigSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DatasourceConfigUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DatasourceConfigVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.DatasourceConfigService;
import com.github.sparkzxl.oauth.administration.platform.domain.model.DatabaseType;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.DatasourceConfigRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.datasource.DataSourceManagerFactory;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.DatasourceConfig;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 数据源配置 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-04-10
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DatasourceConfigServiceImpl implements DatasourceConfigService {

    private final DatasourceConfigRepository datasourceConfigRepository;
    private final DataSourceManagerFactory dataSourceManagerFactory;
    private final com.github.sparkzxl.oauth.administration.platform.application.port.DatasourceTargetPolicy datasourceTargetPolicy;

    /**
     * 分页条件查询
     *
     * @param datasourceConfigDto 数据源配置DTO对象
     * @param page 分页入参
     * @return Page<DatasourceConfigVO>
     * @author zhouxinlei
     * @since 2025-04-10
     */
    @Override
    public Page<DatasourceConfigVO> page(Page<DatasourceConfig> page, DatasourceConfigDTO datasourceConfigDto) {
        queryPageCheck(datasourceConfigDto);
        DatasourceConfig datasourceConfig = convertPageQueryDatasourceConfig(datasourceConfigDto);
        QueryWrapper<DatasourceConfig> queryWrapper = new QueryWrapper<>(datasourceConfig);
        buildPageQueryWrapper(datasourceConfig, queryWrapper);
        Page<DatasourceConfig> datasourceConfigPage = datasourceConfigRepository.page(page, queryWrapper);
        return enhancePageResult(convertDatasourceConfigVoPage(datasourceConfigPage));
    }

    /**
     * 分页条件检查
     *
     * @param datasourceConfigDto 数据源配置DTO对象
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private void queryPageCheck(DatasourceConfigDTO datasourceConfigDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param datasourceConfigDto 数据源配置DTO对象
     * @return DatasourceConfig
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private DatasourceConfig convertPageQueryDatasourceConfig(DatasourceConfigDTO datasourceConfigDto) {
        return DatasourceConfigConvert.INSTANCE.convertDatasourceConfig(datasourceConfigDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param datasourceConfig 数据源配置
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private void buildPageQueryWrapper(DatasourceConfig datasourceConfig, QueryWrapper<DatasourceConfig> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param datasourceConfigVoPage 分页显示VO
     * @return Page<DatasourceConfig>
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private Page<DatasourceConfigVO> enhancePageResult(Page<DatasourceConfigVO> datasourceConfigVoPage) {
        datasourceConfigVoPage.getRecords().forEach(this::applyDbTypeName);
        return datasourceConfigVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<DatasourceConfig>
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private Page<DatasourceConfigVO> convertDatasourceConfigVoPage(Page<DatasourceConfig> page) {
        return DatasourceConfigConvert.INSTANCE.convertDatasourceConfigVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param datasourceConfigDto 数据源配置DTO对象
     * @return List<DatasourceConfigVO>
     * @author zhouxinlei
     * @since 2025-04-10
     */
    @Override
    public List<DatasourceConfigVO> list(DatasourceConfigDTO datasourceConfigDto) {
        queryListCheck(datasourceConfigDto);
        DatasourceConfig datasourceConfig = convertDatasourceConfigListQuery(datasourceConfigDto);
        QueryWrapper<DatasourceConfig> queryWrapper = new QueryWrapper<>(datasourceConfig);
        buildListQueryWrapper(datasourceConfig, queryWrapper);
        List<DatasourceConfig> datasourceConfigList = datasourceConfigRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<DatasourceConfigVO> datasourceConfigVoList = convertDatasourceConfigVoList(datasourceConfigList);
        return enhanceListResult(datasourceConfigVoList);
    }

    /**
     * 集合条件检查
     *
     * @param datasourceConfigDto 数据源配置DTO对象
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private void queryListCheck(DatasourceConfigDTO datasourceConfigDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param datasourceConfigDto 数据源配置DTO对象
     * @return Page<DatasourceConfig>
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private DatasourceConfig convertDatasourceConfigListQuery(DatasourceConfigDTO datasourceConfigDto) {
        return DatasourceConfigConvert.INSTANCE.convertDatasourceConfig(datasourceConfigDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param datasourceConfig 数据源配置
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private void buildListQueryWrapper(DatasourceConfig datasourceConfig, QueryWrapper<DatasourceConfig> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param datasourceConfigList 数据源配置列表
     * @return List<DatasourceConfigVO>
     * @author zhouxinlei
     * @since 2025-04-10
     */
    public List<DatasourceConfigVO> convertDatasourceConfigVoList(List<DatasourceConfig> datasourceConfigList) {
        return DatasourceConfigConvert.INSTANCE.convertDatasourceConfigVoList(datasourceConfigList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param datasourceConfigVoList 数据源配置VO列表
     * @return List<DatasourceConfig>
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private List<DatasourceConfigVO> enhanceListResult(List<DatasourceConfigVO> datasourceConfigVoList) {
        datasourceConfigVoList.forEach(this::applyDbTypeName);
        return datasourceConfigVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return DatasourceConfigVO
     * @author zhouxinlei
     * @since 2025-04-10
     */
    @Override
    public DatasourceConfigVO getById(Long id) {
        DatasourceConfig datasourceConfig = datasourceConfigRepository.getById(id);
        DatasourceConfigVO datasourceConfigVo = convertDatasourceConfigVo(datasourceConfig);
        return enhanceResult(datasourceConfigVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param datasourceConfig 数据源配置
     * @return DatasourceConfigVO
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private DatasourceConfigVO convertDatasourceConfigVo(DatasourceConfig datasourceConfig) {
        return DatasourceConfigConvert.INSTANCE.convertDatasourceConfigVo(datasourceConfig);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param datasourceConfigVO 数据源配置VO
     * @return DatasourceConfig
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private DatasourceConfigVO enhanceResult(DatasourceConfigVO datasourceConfigVO) {
        applyDbTypeName(datasourceConfigVO);
        return datasourceConfigVO;
    }

    /**
     * 为 VO 补充数据库类型友好名。
     *
     * @param vo 数据源配置 VO
     */
    private void applyDbTypeName(DatasourceConfigVO vo) {
        if (vo != null && vo.getDbType() != null && DatabaseType.isSupported(vo.getDbType())) {
            vo.setDbTypeName(DatabaseType.fromName(vo.getDbType()).displayName());
        }
    }

    /**
     * 新增数据源配置
     *
     * @param datasourceConfigSaveDto 数据源配置新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2025-04-10
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(DatasourceConfigSaveDTO datasourceConfigSaveDto) {
        saveCheck(datasourceConfigSaveDto);
        DatasourceConfig datasourceConfig = convertDatasourceConfigSaveModel(datasourceConfigSaveDto);
        return datasourceConfigRepository.save(datasourceConfig);
    }

    /**
     * 保存检查
     *
     * @param datasourceConfigSaveDto 数据源配置保存Dto
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private void saveCheck(DatasourceConfigSaveDTO datasourceConfigSaveDto) {
        assertDatabaseType(datasourceConfigSaveDto.getDbType(), datasourceConfigSaveDto.getHost(),
                datasourceConfigSaveDto.getPort());
        // A-04（2026-11-05）：保存前校验目标地址（私网/元数据拒绝 + databaseName 字符集），
        // 保存动作本身不建立连接
        datasourceTargetPolicy.validateTarget(datasourceConfigSaveDto.getHost(),
                datasourceConfigSaveDto.getDatabaseName());
        ArgumentAssert.isTrue(datasourceConfigRepository.getByCode(datasourceConfigSaveDto.getCode()) == null,
                "数据源编码已存在");
    }

    /**
     * 新增模型转换
     *
     * @param datasourceConfigSaveDto 数据源配置保存Dto
     * @return DatasourceConfig
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private DatasourceConfig convertDatasourceConfigSaveModel(DatasourceConfigSaveDTO datasourceConfigSaveDto) {
        return DatasourceConfigConvert.INSTANCE.convertDatasourceConfig(datasourceConfigSaveDto);
    }

    /**
     * 修改数据源配置
     *
     * @param datasourceConfigUpdateDto 数据源配置修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2025-04-10
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(DatasourceConfigUpdateDTO datasourceConfigUpdateDto) {
        DatasourceConfig existingConfig = datasourceConfigRepository.getById(datasourceConfigUpdateDto.getId());
        updateCheck(datasourceConfigUpdateDto);
        DatasourceConfig datasourceConfig = convertUpdateDatasourceConfigModel(datasourceConfigUpdateDto);
        String password = datasourceConfigUpdateDto.getPassword();
        if (password == null || password.trim().isEmpty()) {
            // 密码留空表示不修改：置空让 update(entity, wrapper) 忽略该字段，保留库中原值。
            datasourceConfig.setPassword(null);
        }
        LambdaUpdateWrapper<DatasourceConfig> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(datasourceConfig, lambdaUpdateWrapper);
        boolean result = datasourceConfigRepository.update(datasourceConfig, lambdaUpdateWrapper);
        if (result && existingConfig != null) {
            dataSourceManagerFactory.evict(existingConfig);
        }
        return result;
    }

    /**
     * 更新检查
     *
     * @param datasourceConfigUpdateDto 数据源配置更新对象
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private void updateCheck(DatasourceConfigUpdateDTO datasourceConfigUpdateDto) {
        assertDatabaseType(datasourceConfigUpdateDto.getDbType(), datasourceConfigUpdateDto.getHost(),
                datasourceConfigUpdateDto.getPort());
        // A-04：更新前同套目标校验
        datasourceTargetPolicy.validateTarget(datasourceConfigUpdateDto.getHost(),
                datasourceConfigUpdateDto.getDatabaseName());
        DatasourceConfig existingByCode = datasourceConfigRepository.getByCode(datasourceConfigUpdateDto.getCode());
        ArgumentAssert.isTrue(existingByCode == null || existingByCode.getId().equals(datasourceConfigUpdateDto.getId()),
                "数据源编码已存在");
    }

    /**
     * 校验数据库类型在受支持集合内，并按类型校验 host/port。
     *
     * @param dbType 数据库类型枚举名
     * @param host   主机
     * @param port   端口
     */
    private void assertDatabaseType(String dbType, String host, Integer port) {
        ArgumentAssert.isTrue(DatabaseType.isSupported(dbType), "数据库类型不受支持");
        if (DatabaseType.fromName(dbType).requiresHostPort()) {
            ArgumentAssert.isTrue(host != null && !host.trim().isEmpty(), "主机不能为空");
            ArgumentAssert.notNull(port, "端口不能为空");
        }
    }

    /**
     * 构建修改条件
     *
     * @param datasourceConfig 数据源配置
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2025-04-10
     */
    private void buildUpdateWrapper(DatasourceConfig datasourceConfig, LambdaUpdateWrapper<DatasourceConfig> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(DatasourceConfig::getId, datasourceConfig.getId());
    }

    /**
     * 修改模型转换
     *
     * @param datasourceConfigUpdateDto 数据源配置更新对象
     * @return DatasourceConfig
     * @author zhouxinlei
     * @since 2025-04-10
     */
    public DatasourceConfig convertUpdateDatasourceConfigModel(DatasourceConfigUpdateDTO datasourceConfigUpdateDto) {
        ArgumentAssert.notNull(datasourceConfigUpdateDto.getId(), "ID不能为空");
        return DatasourceConfigConvert.INSTANCE.convertDatasourceConfig(datasourceConfigUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2025-04-10
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        DatasourceConfig config = datasourceConfigRepository.getById(id);
        boolean result = datasourceConfigRepository.removeById(id);
        if (result && config != null) {
            dataSourceManagerFactory.evict(config);
        }
        return result;
    }

    /**
     * Excel导入
     *
     * @param multipartFile 文件
     * @return Integer
     * @author zhouxinlei
     * @since 2025-04-10
     */
    @Override
    public Integer importExcel(MultipartFile multipartFile) {
        return 0;
    }

    /**
     * Excel导出
     *
     * @param datasourceConfigDto 数据源配置导出DTO
     * @param response            http response
     * @author zhouxinlei
     * @since 2025-04-10
     */
    @Override
    public void exportData(DatasourceConfigDTO datasourceConfigDto, HttpServletResponse response) {

    }
}
