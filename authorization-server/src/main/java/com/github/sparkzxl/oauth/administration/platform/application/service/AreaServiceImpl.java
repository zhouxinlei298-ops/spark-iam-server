package com.github.sparkzxl.oauth.administration.platform.application.service;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.core.tree.TreeUtils;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.mybatis.dto.DeleteDTO;
import com.google.common.collect.Maps;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.platform.application.convert.AreaConvert;
import com.github.sparkzxl.oauth.administration.platform.application.model.AreaDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.AreaSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.AreaTree;
import com.github.sparkzxl.oauth.administration.platform.application.model.AreaUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.AreaVO;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.AreaRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Area;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.AreaLevelEnum;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.client.AreaResponse;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.client.ResponseEntity;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 地区表 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AreaServiceImpl implements AreaService {

    private static final String AMAP_DISTRICT_URL = "https://restapi.amap.com/v3/config/district";

    private final AreaRepository areaRepository;
    private final ObjectMapper objectMapper;

    /**
     * {@inheritDoc}
     */
    @Override
    public Page<AreaVO> page(Page<Area> page, AreaDTO areaDto) {
        queryPageCheck(areaDto);
        Area area = convertPageQueryArea(areaDto);
        QueryWrapper<Area> queryWrapper = new QueryWrapper<>(area);
        buildPageQueryWrapper(area, queryWrapper);
        Page<Area> areaPage = areaRepository.page(page, queryWrapper);
        return enhancePageResult(convertAreaVoPage(areaPage));
    }

    /**
     * 分页条件检查
     *
     * @param areaDto 地区表DTO对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void queryPageCheck(AreaDTO areaDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param areaDto 地区表DTO对象
     * @return AreaResponse
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Area convertPageQueryArea(AreaDTO areaDto) {
        return AreaConvert.INSTANCE.convertArea(areaDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param area 地区表
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildPageQueryWrapper(Area area, QueryWrapper<Area> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param areaVoPage 分页显示VO
     * @return Page<AreaResponse>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Page<AreaVO> enhancePageResult(Page<AreaVO> areaVoPage) {
        areaVoPage.getRecords().forEach(areaVO -> {
        });
        return areaVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<AreaResponse>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Page<AreaVO> convertAreaVoPage(Page<Area> page) {
        return AreaConvert.INSTANCE.convertAreaVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param areaDto 地区表DTO对象
     * @return List<AreaVO>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    public List<AreaVO> list(AreaDTO areaDto) {
        return findList(areaDto, false);
    }

    /** 普通管理展示列表，数据库最多返回500条；完整集合仍使用原list契约。 */
    @Override
    public List<AreaVO> listForManagement(AreaDTO areaDto) {
        return findList(areaDto, true);
    }

    private List<AreaVO> findList(AreaDTO areaDto, boolean managementList) {
        queryListCheck(areaDto);
        Area area = convertAreaListQuery(areaDto);
        QueryWrapper<Area> queryWrapper = new QueryWrapper<>(area);
        buildListQueryWrapper(area, queryWrapper);
        if (CollectionUtils.isNotEmpty(areaDto.getValueList())) {
            queryWrapper.lambda().in(Area::getValue, areaDto.getValueList());
        }
        if (managementList) {
            queryWrapper.last(QueryLimiter.listLimitSql());
        }
        List<Area> areaList = areaRepository.list(queryWrapper);
        List<AreaVO> areaVOList = convertAreaVoList(areaList);
        return enhanceListResult(areaVOList);
    }

    /**
     * 集合条件检查
     *
     * @param areaDto 地区表DTO对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void queryListCheck(AreaDTO areaDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param areaDto 地区表DTO对象
     * @return Page<AreaResponse>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Area convertAreaListQuery(AreaDTO areaDto) {
        return AreaConvert.INSTANCE.convertArea(areaDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param area 地区表
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildListQueryWrapper(Area area, QueryWrapper<Area> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param areaList 地区表列表
     * @return List<AreaVO>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    public List<AreaVO> convertAreaVoList(List<Area> areaList) {
        return AreaConvert.INSTANCE.convertAreaVoList(areaList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param areaVOList 地区表VO列表
     * @return List<AreaResponse>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private List<AreaVO> enhanceListResult(List<AreaVO> areaVOList) {
        areaVOList.forEach(areaVO -> {
        });
        return areaVOList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return AreaVO
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    public AreaVO getById(Long id) {
        Area area = areaRepository.getByIdCache(id);
        AreaVO areaVO = convertAreaVo(area);
        return enhanceResult(areaVO);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public AreaVO getAreaByCode(String code) {
        Area area = areaRepository.getAreaByCode(code);
        AreaVO areaVO = convertAreaVo(area);
        return enhanceResult(areaVO);
    }

    /**
     * 详情显示模型转换
     *
     * @param area 地区表
     * @return AreaVO
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private AreaVO convertAreaVo(Area area) {
        return AreaConvert.INSTANCE.convertAreaVo(area);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param areaVO 地区表VO
     * @return AreaResponse
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private AreaVO enhanceResult(AreaVO areaVO) {
        return areaVO;
    }

    /**
     * 新增地区表
     *
     * @param areaSaveDto 地区表新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(AreaSaveDTO areaSaveDto) {
        saveCheck(areaSaveDto);
        Area area = convertAreaSaveModel(areaSaveDto);
        // 排序/过期在未传时给出确定默认值，避免列级 NOT NULL 无默认值时由数据库报错；
        // 地区类型未指定时默认为自定义：管理端手工新建的是自建地区，留空会被列表按国标展示，
        // 也拿不到可删除的自定义语义；显式传入（国标 / 自定义）时尊重调用方，由管理端表单选择。
        if (area.getSort() == null) {
            area.setSort(0);
        }
        if (area.getIsCustom() == null) {
            area.setIsCustom(1);
        }
        if (area.getIsExpire() == null) {
            area.setIsExpire(0);
        }
        return areaRepository.save(area);
    }

    /**
     * 保存检查
     *
     * @param areaSaveDto 地区表保存Dto
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void saveCheck(AreaSaveDTO areaSaveDto) {
        ArgumentAssert.notNull(areaSaveDto, "地区信息不能为空");
        ArgumentAssert.notBlank(areaSaveDto.getPid(), "上级地区编码不能为空");
        ArgumentAssert.notBlank(areaSaveDto.getValue(), "地区编码不能为空");
        ArgumentAssert.notBlank(areaSaveDto.getLabel(), "地区名称不能为空");
        ArgumentAssert.notNull(areaSaveDto.getLevel(), "地区级别不能为空");
    }

    /**
     * 新增模型转换
     *
     * @param areaSaveDto 地区表保存Dto
     * @return AreaResponse
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Area convertAreaSaveModel(AreaSaveDTO areaSaveDto) {
        return AreaConvert.INSTANCE.convertArea(areaSaveDto);
    }

    /**
     * 修改地区表
     *
     * @param areaUpdateDto 地区表修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(AreaUpdateDTO areaUpdateDto) {
        updateCheck(areaUpdateDto);
        Area area = convertUpdateAreaModel(areaUpdateDto);
        LambdaUpdateWrapper<Area> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(area, lambdaUpdateWrapper);
        return areaRepository.update(area, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param areaUpdateDto 地区表更新对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void updateCheck(AreaUpdateDTO areaUpdateDto) {

    }

    /**
     * 构建修改条件
     *
     * @param area 地区表
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildUpdateWrapper(Area area, LambdaUpdateWrapper<Area> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(Area::getId, area.getId());
    }

    /**
     * 修改模型转换
     *
     * @param areaUpdateDto 地区表更新对象
     * @return AreaResponse
     * @author zhouxinlei
     * @since 2022-12-06
     */
    public Area convertUpdateAreaModel(AreaUpdateDTO areaUpdateDto) {
        ArgumentAssert.notNull(areaUpdateDto.getId(), "ID不能为空");
        return AreaConvert.INSTANCE.convertArea(areaUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        Area area = areaRepository.getByIdCache(id);
        ArgumentAssert.notNull(area, "地区不存在");
        ArgumentAssert.isTrue(Integer.valueOf(1).equals(area.getIsCustom()), "国标地区不允许删除");
        return areaRepository.removeById(id);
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
        areaRepository.listByIds(deleteDto.getIds()).forEach(area ->
                ArgumentAssert.isTrue(Integer.valueOf(1).equals(area.getIsCustom()), "国标地区不允许删除"));
        return areaRepository.removeBatchByIds(deleteDto.getIds());
    }

    /**
     * 地区Tree列表查询
     * <p>
     * 查询条件均为可选：地区编码精确匹配、地区名称右模糊、地区级别与地区类型精确匹配。
     * 过滤后父节点不在结果集中的节点，由 {@link TreeUtils#buildTree} 提升为根节点，不会丢数据。
     * </p>
     *
     * @param areaDto 地区表DTO对象
     * @return List<AreaTree>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    public List<AreaTree> areaTreeList(AreaDTO areaDto) {
        LambdaQueryWrapper<Area> queryWrapper = new LambdaQueryWrapper<Area>()
                .eq(StringUtils.isNotEmpty(areaDto.getValue()), Area::getValue, areaDto.getValue())
                .likeRight(StringUtils.isNotEmpty(areaDto.getLabel()), Area::getLabel, areaDto.getLabel())
                .eq(areaDto.getLevel() != null, Area::getLevel, areaDto.getLevel())
                .eq(areaDto.getIsCustom() != null, Area::getIsCustom, areaDto.getIsCustom());
        List<Area> areaList = areaRepository.list(queryWrapper);
        List<AreaTree> areaTreeList = AreaConvert.INSTANCE.convertAreaTree(areaList);
        return TreeUtils.buildTree(areaTreeList);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean saveActiveArea(Integer subDistrict) {
        Map<String, Object> queryMap = Maps.newHashMap();
        queryMap.put("subdistrict", subDistrict);
        queryMap.put("key", "7ec28624f4f863094a3a9e0666f5734f");
        String responseBody = HttpUtil.get(AMAP_DISTRICT_URL, queryMap);
        ResponseEntity responseEntity;
        try {
            responseEntity = objectMapper.readValue(responseBody, ResponseEntity.class);
        } catch (Exception exception) {
            throw new IllegalStateException("高德行政区划接口响应解析失败", exception);
        }
        List<AreaResponse> areaList = responseEntity.getDistricts();
        areaList.forEach(country -> {
            // 获取国家下面的所有省份
            List<AreaResponse> provinceList = country.getDistricts();
            // 排序
            provinceList = provinceList.stream().sorted(Comparator.comparing(AreaResponse::getCode)).collect(Collectors.toList());
            AtomicInteger sortNumbers = new AtomicInteger(0);
            provinceList.forEach(province -> {
                Integer sortNumber = sortNumbers.getAndIncrement();
                // 保存数据
                if (StrUtil.equals(AreaLevelEnum.PROVINCE.name().toLowerCase(Locale.ROOT), province.getLevel())) {
                    province.setParentCode(0L);
                }
                Area area = convertArea(province);
                area.setSort(sortNumber);
                if (areaRepository.save(area)) {
                    List<AreaResponse> cityList = province.getDistricts();
                    recursion(cityList, province.getCode());
                }
            });
        });
        return true;
    }

    /**
     * 递归。
     *
     * @param cityList   city列表
     * @param parentCode 父级编码参数
     */
    public void recursion(List<AreaResponse> cityList, Long parentCode) {
        if (CollectionUtils.isEmpty(cityList)) {
            return;
        }
        cityList = cityList.stream().sorted(Comparator.comparing(AreaResponse::getCode)).collect(Collectors.toList());
        // 对街道,乡镇adCode特殊处理
        for (int i = 0; i < cityList.size(); i++) {
            AreaResponse area = cityList.get(i);
            if (StrUtil.equals(AreaLevelEnum.STREET.name().toLowerCase(Locale.ROOT), area.getLevel())) {
                Long streetId = Long.valueOf(String.valueOf(area.getCode()).concat(String.format("%02d", i + 1)));
                area.setCode(streetId);
            }
        }
        AtomicInteger sortNumbers = new AtomicInteger(0);
        cityList.forEach(child -> {
            // 设置父id
            if (StrUtil.equals(AreaLevelEnum.PROVINCE.name().toLowerCase(Locale.ROOT), child.getLevel())) {
                child.setParentCode(0L);
            } else {
                child.setParentCode(parentCode);
            }
            Integer sortNumber = sortNumbers.getAndIncrement();
            // 保存数据
            Area area = convertArea(child);
            area.setSort(sortNumber);
            if (areaRepository.save(area)) {
                if (!CollectionUtils.isEmpty(child.getDistricts())) {
                    recursion(child.getDistricts(), child.getCode());
                }
            }
        });
    }

    private Area convertArea(AreaResponse areaResponse) {
        if (areaResponse == null) {
            return null;
        }
        Area area = new Area();
        area.setValue(String.valueOf(areaResponse.getCode()));
        area.setLabel(areaResponse.getName());
        area.setPid(String.valueOf(areaResponse.getParentCode()));
        area.setLevel(convertActiveLevel(areaResponse.getLevel()));

        return area;
    }

    private Integer convertActiveLevel(String level) {
        if ("province".equals(level)) {
            return 1;
        } else if ("city".equals(level)) {
            return 2;

        } else if ("district".equals(level)) {
            return 3;

        } else if ("street".equals(level)) {
            return 4;
        }
        return null;
    }

}
