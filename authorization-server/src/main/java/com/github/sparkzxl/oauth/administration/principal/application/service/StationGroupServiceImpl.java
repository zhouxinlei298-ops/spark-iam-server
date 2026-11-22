package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import com.github.sparkzxl.oauth.administration.principal.application.convert.StationGroupConvert;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationGroupDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationGroupSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationGroupUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.StationGroupVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.StationGroupService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.StationGroupRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.StationRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Station;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.StationGroup;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 岗位组 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-12-17
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StationGroupServiceImpl implements StationGroupService {

    private final StationGroupRepository stationGroupRepository;
    private final StationRepository stationRepository;

    /**
     * 分页条件查询
     *
     * @param stationGroupDto 岗位组DTO对象
     * @param page 分页入参
     * @return Page<StationGroupVO>
     * @author zhouxinlei
     * @since 2024-12-17
     */
    @Override
    public Page<StationGroupVO> page(Page<StationGroup> page, StationGroupDTO stationGroupDto) {
        queryPageCheck(stationGroupDto);
        StationGroup stationGroup = convertPageQueryStationGroup(stationGroupDto);
        QueryWrapper<StationGroup> queryWrapper = new QueryWrapper<>(stationGroup);
        buildPageQueryWrapper(stationGroup, queryWrapper);
        Page<StationGroup> stationGroupPage = stationGroupRepository.page(page, queryWrapper);
        return enhancePageResult(convertStationGroupVoPage(stationGroupPage));
    }

    /**
     * 分页条件检查
     *
     * @param stationGroupDto 岗位组DTO对象
     * @author zhouxinlei
     * @since 2024-12-17
     */
    private void queryPageCheck(StationGroupDTO stationGroupDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param stationGroupDto 岗位组DTO对象
     * @return StationGroup
     * @author zhouxinlei
     * @since 2024-12-17
     */
    private StationGroup convertPageQueryStationGroup(StationGroupDTO stationGroupDto) {
        return StationGroupConvert.INSTANCE.convertStationGroup(stationGroupDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param stationGroup 岗位组
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2024-12-17
     */
    private void buildPageQueryWrapper(StationGroup stationGroup, QueryWrapper<StationGroup> queryWrapper) {
        queryWrapper.lambda().orderByAsc(StationGroup::getSort);
    }

    /**
     * 分页,增强返回参数追加
     *
     * @param stationGroupVoPage 分页显示VO
     * @return Page<StationGroup>
     * @author zhouxinlei
     * @since 2024-12-17
     */
    private Page<StationGroupVO> enhancePageResult(Page<StationGroupVO> stationGroupVoPage) {
        if (CollectionUtils.isNotEmpty(stationGroupVoPage.getRecords())) {
            List<String> codeList = stationGroupVoPage.getRecords().stream().map(StationGroupVO::getCode).collect(Collectors.toList());
            List<Station> stationList = stationRepository.list(new LambdaQueryWrapper<Station>().in(Station::getType, codeList));
            Map<String, Long> stationCountMap = stationList.stream().collect(Collectors.groupingBy(Station::getType, Collectors.counting()));
            stationGroupVoPage.getRecords().forEach(roleGroupVo -> {
                Long count = stationCountMap.getOrDefault(roleGroupVo.getCode(), 0L);
                roleGroupVo.setCount(count.intValue());
            });
        }
        return stationGroupVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<StationGroup>
     * @author zhouxinlei
     * @since 2024-12-17
     */
    private Page<StationGroupVO> convertStationGroupVoPage(Page<StationGroup> page) {
        return StationGroupConvert.INSTANCE.convertStationGroupVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param stationGroupDto 岗位组DTO对象
     * @return List<StationGroupVO>
     * @author zhouxinlei
     * @since 2024-12-17
     */
    @Override
    public List<StationGroupVO> list(StationGroupDTO stationGroupDto) {
        queryListCheck(stationGroupDto);
        StationGroup stationGroup = convertStationGroupListQuery(stationGroupDto);
        QueryWrapper<StationGroup> queryWrapper = new QueryWrapper<>(stationGroup);
        buildListQueryWrapper(stationGroup, queryWrapper);
        List<StationGroup> stationGroupList = stationGroupRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<StationGroupVO> stationGroupVoList = convertStationGroupVoList(stationGroupList);
        return enhanceListResult(stationGroupVoList);
    }

    /**
     * 集合条件检查
     *
     * @param stationGroupDto 岗位组DTO对象
     * @author zhouxinlei
     * @since 2024-12-17
     */
    private void queryListCheck(StationGroupDTO stationGroupDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param stationGroupDto 岗位组DTO对象
     * @return Page<StationGroup>
     * @author zhouxinlei
     * @since 2024-12-17
     */
    private StationGroup convertStationGroupListQuery(StationGroupDTO stationGroupDto) {
        return StationGroupConvert.INSTANCE.convertStationGroup(stationGroupDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param stationGroup 岗位组
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2024-12-17
     */
    private void buildListQueryWrapper(StationGroup stationGroup, QueryWrapper<StationGroup> queryWrapper) {
        queryWrapper.lambda().orderByAsc(StationGroup::getSort);
    }

    /**
     * 列表显示模型转换
     *
     * @param stationGroupList 岗位组列表
     * @return List<StationGroupVO>
     * @author zhouxinlei
     * @since 2024-12-17
     */
    public List<StationGroupVO> convertStationGroupVoList(List<StationGroup> stationGroupList) {
        return StationGroupConvert.INSTANCE.convertStationGroupVoList(stationGroupList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param stationGroupVoList 岗位组VO列表
     * @return List<StationGroup>
     * @author zhouxinlei
     * @since 2024-12-17
     */
    private List<StationGroupVO> enhanceListResult(List<StationGroupVO> stationGroupVoList) {
        stationGroupVoList.forEach(stationGroupVO -> {
        });
        return stationGroupVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return StationGroupVO
     * @author zhouxinlei
     * @since 2024-12-17
     */
    @Override
    public StationGroupVO getById(Long id) {
        StationGroup stationGroup = stationGroupRepository.getById(id);
        StationGroupVO stationGroupVo = convertStationGroupVo(stationGroup);
        return enhanceResult(stationGroupVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param stationGroup 岗位组
     * @return StationGroupVO
     * @author zhouxinlei
     * @since 2024-12-17
     */
    private StationGroupVO convertStationGroupVo(StationGroup stationGroup) {
        return StationGroupConvert.INSTANCE.convertStationGroupVo(stationGroup);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param stationGroupVO 岗位组VO
     * @return StationGroup
     * @author zhouxinlei
     * @since 2024-12-17
     */
    private StationGroupVO enhanceResult(StationGroupVO stationGroupVO) {
        return stationGroupVO;
    }

    /**
     * 新增岗位组
     *
     * @param stationGroupSaveDto 岗位组新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2024-12-17
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(StationGroupSaveDTO stationGroupSaveDto) {
        saveCheck(stationGroupSaveDto);
        StationGroup stationGroup = convertStationGroupSaveModel(stationGroupSaveDto);
        return stationGroupRepository.save(stationGroup);
    }

    /**
     * 保存检查
     *
     * @param stationGroupSaveDto 岗位组保存Dto
     * @author zhouxinlei
     * @since 2024-12-17
     */
    private void saveCheck(StationGroupSaveDTO stationGroupSaveDto) {
        String code = stationGroupSaveDto.getCode();
        long count = stationGroupRepository.count(new LambdaQueryWrapper<StationGroup>().eq(StationGroup::getCode, code));
        ArgumentAssert.isTrue(count == 0, "岗位类别编码不能重复");
    }

    /**
     * 新增模型转换
     *
     * @param stationGroupSaveDto 岗位组保存Dto
     * @return StationGroup
     * @author zhouxinlei
     * @since 2024-12-17
     */
    private StationGroup convertStationGroupSaveModel(StationGroupSaveDTO stationGroupSaveDto) {
        return StationGroupConvert.INSTANCE.convertStationGroup(stationGroupSaveDto);
    }

    /**
     * 修改岗位组
     *
     * @param stationGroupUpdateDto 岗位组修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2024-12-17
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(StationGroupUpdateDTO stationGroupUpdateDto) {
        updateCheck(stationGroupUpdateDto);
        StationGroup stationGroup = convertUpdateStationGroupModel(stationGroupUpdateDto);
        LambdaUpdateWrapper<StationGroup> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(stationGroup, lambdaUpdateWrapper);
        return stationGroupRepository.update(stationGroup, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param stationGroupUpdateDto 岗位组更新对象
     * @author zhouxinlei
     * @since 2024-12-17
     */
    private void updateCheck(StationGroupUpdateDTO stationGroupUpdateDto) {
        String code = stationGroupUpdateDto.getCode();
        long count = stationGroupRepository.count(new LambdaQueryWrapper<StationGroup>()
                .eq(StationGroup::getCode, code)
                .ne(StationGroup::getId, stationGroupUpdateDto.getId()));
        ArgumentAssert.isTrue(count == 0, "岗位类别编码不能重复");
    }

    /**
     * 构建修改条件
     *
     * @param stationGroup 岗位组
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2024-12-17
     */
    private void buildUpdateWrapper(StationGroup stationGroup, LambdaUpdateWrapper<StationGroup> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(StationGroup::getId, stationGroup.getId());
    }

    /**
     * 修改模型转换
     *
     * @param stationGroupUpdateDto 岗位组更新对象
     * @return StationGroup
     * @author zhouxinlei
     * @since 2024-12-17
     */
    public StationGroup convertUpdateStationGroupModel(StationGroupUpdateDTO stationGroupUpdateDto) {
        ArgumentAssert.notNull(stationGroupUpdateDto.getId(), "ID不能为空");
        return StationGroupConvert.INSTANCE.convertStationGroup(stationGroupUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2024-12-17
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return stationGroupRepository.removeById(id);
    }

    /**
     * Excel导入
     *
     * @param multipartFile 文件
     * @return Integer
     * @author zhouxinlei
     * @since 2024-12-17
     */
    @Override
    public Integer importExcel(MultipartFile multipartFile) {
        return 0;
    }

    /**
     * Excel导出
     *
     * @param stationGroupDto 岗位组导出DTO
     * @param response        http response
     * @author zhouxinlei
     * @since 2024-12-17
     */
    @Override
    public void exportData(StationGroupDTO stationGroupDto, HttpServletResponse response) {

    }
}
