package org.apollo.oauth.administration.organization.application.service;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.mybatis.dto.DeleteDTO;
import com.google.common.collect.Lists;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.access.application.service.ExtendedAttributeService;
import org.apollo.oauth.administration.identity.application.convert.UserConvert;
import org.apollo.oauth.administration.identity.application.model.UserVO;
import org.apollo.oauth.administration.identity.domain.repository.UserRepository;
import org.apollo.oauth.administration.identity.domain.repository.UserRoleRelationRepository;
import org.apollo.oauth.administration.identity.infrastructure.entity.User;
import org.apollo.oauth.administration.identity.infrastructure.entity.UserRoleRelation;
import org.apollo.oauth.administration.organization.application.convert.StationConvert;
import org.apollo.oauth.administration.organization.application.model.StationDTO;
import org.apollo.oauth.administration.organization.application.model.StationSaveDTO;
import org.apollo.oauth.administration.organization.application.model.StationUpdateDTO;
import org.apollo.oauth.administration.organization.application.model.StationVO;
import org.apollo.oauth.administration.organization.application.service.StationService;
import org.apollo.oauth.administration.organization.domain.repository.StationRepository;
import org.apollo.oauth.administration.organization.infrastructure.entity.Station;
import org.apollo.oauth.administration.shared.domain.constant.enums.RelationTypeEnum;
import org.apollo.oauth.administration.shared.domain.constant.enums.TemplateTypeEnum;
import org.apollo.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 岗位信息 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StationServiceImpl implements StationService {

    private final StationRepository stationRepository;
    private final UserRepository userRepository;
    private final ExtendedAttributeService extendedAttributeService;
    private final UserRoleRelationRepository userRoleRelationRepository;

    /**
     * 分页条件查询
     *
     * @param stationDto: 岗位信息DTO对象
     * @param page:       分页入参
     * @return Page<StationVO>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    public Page<StationVO> page(Page<Station> page, StationDTO stationDto) {
        queryPageCheck(stationDto);
        Station station = convertPageQueryStation(stationDto);
        QueryWrapper<Station> queryWrapper = new QueryWrapper<>();
        buildPageQueryWrapper(station, queryWrapper);
        if (CollectionUtils.isNotEmpty(stationDto.getConditionList())) {
            List<Long> ownerIdList = extendedAttributeService.findOwnerIds(TemplateTypeEnum.STATION.getCode(), stationDto.getConditionList());
            if (CollectionUtils.isNotEmpty(ownerIdList)) {
                queryWrapper.lambda().in(Station::getId, ownerIdList);
            } else {
                return new Page<>(page.getCurrent(), page.getSize());
            }
        }
        Page<Station> stationPage = stationRepository.page(page, queryWrapper);
        return enhancePageResult(convertStationVoPage(stationPage));
    }

    /**
     * 分页条件检查
     *
     * @param stationDto: 岗位信息DTO对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void queryPageCheck(StationDTO stationDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param stationDto: 岗位信息DTO对象
     * @return Station
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Station convertPageQueryStation(StationDTO stationDto) {
        return StationConvert.INSTANCE.convertStation(stationDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param station:      岗位信息
     * @param queryWrapper: 查询Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildPageQueryWrapper(Station station, QueryWrapper<Station> queryWrapper) {
        queryWrapper.lambda().eq(StringUtils.isNotEmpty(station.getType()), Station::getType, station.getType());
        queryWrapper.lambda().like(StringUtils.isNotEmpty(station.getName()), Station::getName, station.getName());
        queryWrapper.lambda().eq(ObjectUtils.isNotEmpty(station.getStatus()), Station::getStatus, station.getStatus());
        queryWrapper.lambda().orderByDesc(Station::getCreatedAt);
    }

    /**
     * 分页,增强返回参数追加
     *
     * @param stationVoPage: 分页显示VO
     * @return Page<Station>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Page<StationVO> enhancePageResult(Page<StationVO> stationVoPage) {
        return stationVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page: 分页显示VO
     * @return Page<Station>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Page<StationVO> convertStationVoPage(Page<Station> page) {
        return StationConvert.INSTANCE.convertStationVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param stationDto: 岗位信息DTO对象
     * @return List<StationVO>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    public List<StationVO> list(StationDTO stationDto) {
        return findList(stationDto, false);
    }

    /** 普通管理展示列表，数据库最多返回500条；完整集合仍使用原list契约。 */
    @Override
    public List<StationVO> listForManagement(StationDTO stationDto) {
        return findList(stationDto, true);
    }

    private List<StationVO> findList(StationDTO stationDto, boolean managementList) {
        queryListCheck(stationDto);
        Station station = convertStationListQuery(stationDto);
        QueryWrapper<Station> queryWrapper = new QueryWrapper<>();
        buildListQueryWrapper(station, queryWrapper);
        queryWrapper.lambda().in(CollectionUtils.isNotEmpty(stationDto.getIdList()),
                Station::getId, stationDto.getIdList());
        if (CollectionUtils.isNotEmpty(stationDto.getConditionList())) {
            List<Long> ownerIdList = extendedAttributeService.findOwnerIds(TemplateTypeEnum.STATION.getCode(), stationDto.getConditionList());
            if (CollectionUtils.isNotEmpty(ownerIdList)) {
                queryWrapper.lambda().in(Station::getId, ownerIdList);
            } else {
                return Collections.emptyList();
            }
        }
        if (managementList) {
            queryWrapper.last(QueryLimiter.listLimitSql());
        }
        List<Station> stationList = stationRepository.list(queryWrapper);
        List<StationVO> stationVoList = convertStationVoList(stationList);
        return enhanceListResult(stationVoList);
    }

    /**
     * 集合条件检查
     *
     * @param stationDto: 岗位信息DTO对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void queryListCheck(StationDTO stationDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param stationDto: 岗位信息DTO对象
     * @return Page<Station>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Station convertStationListQuery(StationDTO stationDto) {
        return StationConvert.INSTANCE.convertStation(stationDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param station:      岗位信息
     * @param queryWrapper: 查询Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildListQueryWrapper(Station station, QueryWrapper<Station> queryWrapper) {
        queryWrapper.lambda().eq(StringUtils.isNotEmpty(station.getType()), Station::getType, station.getType());
        queryWrapper.lambda().like(StringUtils.isNotEmpty(station.getName()), Station::getName, station.getName());
        queryWrapper.lambda().eq(ObjectUtils.isNotEmpty(station.getStatus()), Station::getStatus, station.getStatus());
    }

    /**
     * 列表显示模型转换
     *
     * @param stationList: 岗位信息列表
     * @return List<StationVO>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    public List<StationVO> convertStationVoList(List<Station> stationList) {
        return StationConvert.INSTANCE.convertStationVoList(stationList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param stationVoList: 岗位信息VO列表
     * @return List<Station>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private List<StationVO> enhanceListResult(List<StationVO> stationVoList) {
        if (CollectionUtils.isNotEmpty(stationVoList)) {
            List<String> stationIdList = stationVoList.stream().map(x -> String.valueOf(x.getId())).collect(Collectors.toList());
            List<UserRoleRelation> userRoleRelationList = userRoleRelationRepository.list(new LambdaQueryWrapper<UserRoleRelation>()
                    .eq(UserRoleRelation::getRelationType, RelationTypeEnum.STATION.getCode())
                    .in(UserRoleRelation::getRelationId, stationIdList));
            Map<Long, Integer> stationUserCountMap = userRoleRelationList.stream()
                    .collect(Collectors.groupingBy((x) -> Long.valueOf(x.getRelationId()),
                            Collectors.collectingAndThen(
                                    Collectors.mapping(
                                            UserRoleRelation::getUserId,
                                            Collectors.toSet()
                                    ),
                                    Set::size
                            )
                    ));
            stationVoList.forEach(stationVo -> {
                Integer userCount = stationUserCountMap.getOrDefault(stationVo.getId(), 0);
                stationVo.setMembers(userCount);
            });
        }
        return stationVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id: id
     * @return StationVO
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    public StationVO getById(Long id) {
        Station station = stationRepository.getByIdCache(id);
        StationVO stationVo = convertStationVo(station);
        return enhanceResult(stationVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param station: 岗位信息
     * @return StationVO
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private StationVO convertStationVo(Station station) {
        return StationConvert.INSTANCE.convertStationVo(station);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param stationVo: 岗位信息VO
     * @return Station
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private StationVO enhanceResult(StationVO stationVo) {
        return stationVo;
    }

    /**
     * 新增岗位信息
     *
     * @param stationSaveDto 岗位信息新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public Long save(StationSaveDTO stationSaveDto) {
        saveCheck(stationSaveDto);
        Station station = convertStationSaveModel(stationSaveDto);
        boolean saved = stationRepository.save(station);
        if (saved) {
            extendedAttributeService.saveExtendedAttribute(TemplateTypeEnum.STATION.getCode(), station.getId(), stationSaveDto);
        }
        return station.getId();
    }

    /**
     * 保存检查
     *
     * @param stationSaveDto: 岗位信息保存Dto
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void saveCheck(StationSaveDTO stationSaveDto) {
        String name = stationSaveDto.getName();
        ArgumentAssert.notEmpty(name, "岗位名称不能为空");
        long count = stationRepository.count(new LambdaQueryWrapper<Station>()
                .eq(Station::getName, name));
        ArgumentAssert.isFalse(count > 0, "岗位名称不能重复");
        if (StringUtils.isNotEmpty(stationSaveDto.getCode())) {
            long codeCount = stationRepository.count(new LambdaQueryWrapper<Station>()
                    .eq(Station::getCode, stationSaveDto.getCode()));
            ArgumentAssert.isFalse(codeCount > 0, "岗位编码不能重复");
        } else {
            stationSaveDto.setCode(IdUtil.objectId());
        }
    }

    /**
     * 新增模型转换
     *
     * @param stationSaveDto: 岗位信息保存Dto
     * @return Station
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Station convertStationSaveModel(StationSaveDTO stationSaveDto) {
        return StationConvert.INSTANCE.convertStation(stationSaveDto);
    }

    /**
     * 修改岗位信息
     *
     * @param stationUpdateDto 岗位信息修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public Long updateById(StationUpdateDTO stationUpdateDto) {
        updateCheck(stationUpdateDto);
        Station station = convertUpdateStationModel(stationUpdateDto);
        LambdaUpdateWrapper<Station> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(station, lambdaUpdateWrapper);
        boolean updated = stationRepository.updateById(station);
        if (updated) {
            extendedAttributeService.saveExtendedAttribute(TemplateTypeEnum.STATION.getCode(), station.getId(), stationUpdateDto);
        }
        return station.getId();
    }

    /**
     * 更新检查
     *
     * @param stationUpdateDto: 岗位信息更新对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void updateCheck(StationUpdateDTO stationUpdateDto) {
        ArgumentAssert.notNull(stationUpdateDto.getId(), "主键ID不能为空");
        String name = stationUpdateDto.getName();
        ArgumentAssert.notEmpty(name, "岗位名称不能为空");
        long count = stationRepository.count(new LambdaQueryWrapper<Station>().ne(Station::getId, stationUpdateDto.getId())
                .eq(Station::getName, name));
        ArgumentAssert.isFalse(count > 0, "岗位名称不能重复");
    }

    /**
     * 构建修改条件
     *
     * @param station:       岗位信息
     * @param updateWrapper: 更新Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildUpdateWrapper(Station station, LambdaUpdateWrapper<Station> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(Station::getId, station.getId());
    }

    /**
     * 修改模型转换
     *
     * @param stationUpdateDto: 岗位信息更新对象
     * @return Station
     * @author zhouxinlei
     * @since 2022-12-06
     */
    public Station convertUpdateStationModel(StationUpdateDTO stationUpdateDto) {
        ArgumentAssert.notNull(stationUpdateDto.getId(), "ID不能为空");
        return StationConvert.INSTANCE.convertStation(stationUpdateDto);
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
        boolean removed = stationRepository.removeById(id);
        if (removed) {
            extendedAttributeService.deleteByOwnerId(TemplateTypeEnum.STATION.getCode(), id);
            userRoleRelationRepository.remove(new LambdaQueryWrapper<UserRoleRelation>()
                    .eq(UserRoleRelation::getRelationType, RelationTypeEnum.STATION.getCode())
                    .eq(UserRoleRelation::getRelationId, id));
        }
        return removed;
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
        List<Long> ids = deleteDto.getIds();
        ArgumentAssert.notNull(ids, "id集合不能为空");
        boolean removed = stationRepository.removeByIds(ids);
        if (removed) {
            extendedAttributeService.deleteByOwnerIds(TemplateTypeEnum.STATION.getCode(), ids);
            userRoleRelationRepository.remove(new LambdaQueryWrapper<UserRoleRelation>()
                    .eq(UserRoleRelation::getRelationType, RelationTypeEnum.STATION.getCode())
                    .in(UserRoleRelation::getRelationId, ids));
        }
        return removed;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<UserVO> stationUserList(StationDTO stationDto) {
        List<Long> finalStationIdList = Lists.newArrayList();
        if (CollectionUtils.isNotEmpty(stationDto.getIdList())) {
            finalStationIdList.addAll(stationDto.getIdList());
        }
        if (CollectionUtils.isEmpty(finalStationIdList)) {
            return Collections.emptyList();
        }
        List<UserRoleRelation> userRoleRelationList = userRoleRelationRepository.list(new LambdaQueryWrapper<UserRoleRelation>()
                .eq(UserRoleRelation::getRelationType, RelationTypeEnum.STATION.getCode())
                .in(UserRoleRelation::getRelationId, finalStationIdList));
        if (CollectionUtils.isNotEmpty(userRoleRelationList)) {
            List<Long> userIdList = userRoleRelationList.stream().map(UserRoleRelation::getUserId).distinct().collect(Collectors.toList());
            List<User> userList = userRepository.listByIds(userIdList);
            return UserConvert.INSTANCE.convertUserVoList(userList);
        }
        return Collections.emptyList();
    }
}
