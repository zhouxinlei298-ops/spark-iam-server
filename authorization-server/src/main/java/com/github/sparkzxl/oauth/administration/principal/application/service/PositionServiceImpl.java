package com.github.sparkzxl.oauth.administration.principal.application.service;

import cn.hutool.core.util.IdUtil;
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
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.principal.application.convert.PositionConvert;
import com.github.sparkzxl.oauth.administration.principal.application.model.PositionDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PositionSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PositionUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PositionVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.PositionService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.OrganizationRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.PositionRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Organization;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Position;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 职位信息 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-04-24
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PositionServiceImpl implements PositionService {

    private final PositionRepository positionRepository;
    private final OrganizationRepository organizationRepository;

    /**
     * 分页条件查询
     *
     * @param positionDto 职位信息DTO对象
     * @param page 分页入参
     * @return Page<PositionVO>
     * @author zhouxinlei
     * @since 2025-04-24
     */
    @Override
    public Page<PositionVO> page(Page<Position> page, PositionDTO positionDto) {
        queryPageCheck(positionDto);
        Position position = convertPageQueryPosition(positionDto);
        QueryWrapper<Position> queryWrapper = new QueryWrapper<>(position);
        buildPageQueryWrapper(position, queryWrapper);
        Page<Position> positionPage = positionRepository.page(page, queryWrapper);
        return enhancePageResult(convertPositionVoPage(positionPage));
    }

    /**
     * 分页条件检查
     *
     * @param positionDto 职位信息DTO对象
     * @author zhouxinlei
     * @since 2025-04-24
     */
    private void queryPageCheck(PositionDTO positionDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param positionDto 职位信息DTO对象
     * @return Position
     * @author zhouxinlei
     * @since 2025-04-24
     */
    private Position convertPageQueryPosition(PositionDTO positionDto) {
        return PositionConvert.INSTANCE.convertPosition(positionDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param position 职位信息
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2025-04-24
     */
    private void buildPageQueryWrapper(Position position, QueryWrapper<Position> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param positionVoPage 分页显示VO
     * @return Page<Position>
     * @author zhouxinlei
     * @since 2025-04-24
     */
    private Page<PositionVO> enhancePageResult(Page<PositionVO> positionVoPage) {
        if (CollectionUtils.isEmpty(positionVoPage.getRecords())) {
            return positionVoPage;
        }
        List<Long> organizationIdList = positionVoPage.getRecords().stream().map(PositionVO::getOrganizationId).distinct().collect(Collectors.toList());
        List<Organization> organizationList = organizationRepository.listByIds(organizationIdList);
        Map<Long, Organization> organizationMap = organizationList.stream().collect(Collectors.toMap(Organization::getId, k -> k));
        positionVoPage.getRecords().forEach(positionVo -> {
            Organization organization = organizationMap.get(positionVo.getOrganizationId());
            if (ObjectUtils.isNotEmpty(organization)) {
                positionVo.setOrganizationName(organization.getLabel());
            }
        });
        return positionVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<Position>
     * @author zhouxinlei
     * @since 2025-04-24
     */
    private Page<PositionVO> convertPositionVoPage(Page<Position> page) {
        return PositionConvert.INSTANCE.convertPositionVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param positionDto 职位信息DTO对象
     * @return List<PositionVO>
     * @author zhouxinlei
     * @since 2025-04-24
     */
    @Override
    public List<PositionVO> list(PositionDTO positionDto) {
        queryListCheck(positionDto);
        Position position = convertPositionListQuery(positionDto);
        QueryWrapper<Position> queryWrapper = new QueryWrapper<>(position);
        buildListQueryWrapper(position, queryWrapper);
        List<Position> positionList = positionRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<PositionVO> positionVoList = convertPositionVoList(positionList);
        return enhanceListResult(positionVoList);
    }

    /**
     * 集合条件检查
     *
     * @param positionDto 职位信息DTO对象
     * @author zhouxinlei
     * @since 2025-04-24
     */
    private void queryListCheck(PositionDTO positionDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param positionDto 职位信息DTO对象
     * @return Page<Position>
     * @author zhouxinlei
     * @since 2025-04-24
     */
    private Position convertPositionListQuery(PositionDTO positionDto) {
        return PositionConvert.INSTANCE.convertPosition(positionDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param position 职位信息
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2025-04-24
     */
    private void buildListQueryWrapper(Position position, QueryWrapper<Position> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param positionList 职位信息列表
     * @return List<PositionVO>
     * @author zhouxinlei
     * @since 2025-04-24
     */
    public List<PositionVO> convertPositionVoList(List<Position> positionList) {
        return PositionConvert.INSTANCE.convertPositionVoList(positionList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param positionVoList 职位信息VO列表
     * @return List<Position>
     * @author zhouxinlei
     * @since 2025-04-24
     */
    private List<PositionVO> enhanceListResult(List<PositionVO> positionVoList) {
        positionVoList.forEach(positionVo -> {
        });
        return positionVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return PositionVO
     * @author zhouxinlei
     * @since 2025-04-24
     */
    @Override
    public PositionVO getById(Long id) {
        Position position = positionRepository.getById(id);
        PositionVO positionVo = convertPositionVo(position);
        return enhanceResult(positionVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param position 职位信息
     * @return PositionVO
     * @author zhouxinlei
     * @since 2025-04-24
     */
    private PositionVO convertPositionVo(Position position) {
        return PositionConvert.INSTANCE.convertPositionVo(position);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param positionVo 职位信息VO
     * @return Position
     * @author zhouxinlei
     * @since 2025-04-24
     */
    private PositionVO enhanceResult(PositionVO positionVo) {
        return positionVo;
    }

    /**
     * 新增职位信息
     *
     * @param positionSaveDto 职位信息新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2025-04-24
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(PositionSaveDTO positionSaveDto) {
        saveCheck(positionSaveDto);
        Position position = convertPositionSaveModel(positionSaveDto);
        return positionRepository.save(position);
    }

    /**
     * 保存检查
     *
     * @param positionSaveDto 职位信息保存Dto
     * @author zhouxinlei
     * @since 2025-04-24
     */
    private void saveCheck(PositionSaveDTO positionSaveDto) {
        Long organizationId = positionSaveDto.getOrganizationId();
        Organization organization = organizationRepository.getById(organizationId);
        ArgumentAssert.notNull(organization, "组织机构不能为空");
        positionSaveDto.setType(organization.getOrganizationType());
        if (StringUtils.isNotEmpty(positionSaveDto.getCode())) {
            long codeCount = positionRepository.count(new LambdaQueryWrapper<Position>()
                    .eq(Position::getCode, positionSaveDto.getCode()));
            ArgumentAssert.isFalse(codeCount > 0, "职位编码不能重复");
        } else {
            positionSaveDto.setCode(IdUtil.objectId());
        }
    }

    /**
     * 新增模型转换
     *
     * @param positionSaveDto 职位信息保存Dto
     * @return Position
     * @author zhouxinlei
     * @since 2025-04-24
     */
    private Position convertPositionSaveModel(PositionSaveDTO positionSaveDto) {
        return PositionConvert.INSTANCE.convertPosition(positionSaveDto);
    }

    /**
     * 修改职位信息
     *
     * @param positionUpdateDto 职位信息修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2025-04-24
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(PositionUpdateDTO positionUpdateDto) {
        updateCheck(positionUpdateDto);
        Position position = convertUpdatePositionModel(positionUpdateDto);
        LambdaUpdateWrapper<Position> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(position, lambdaUpdateWrapper);
        return positionRepository.update(position, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param positionUpdateDto 职位信息更新对象
     * @author zhouxinlei
     * @since 2025-04-24
     */
    private void updateCheck(PositionUpdateDTO positionUpdateDto) {
        Long organizationId = positionUpdateDto.getOrganizationId();
        Organization organization = organizationRepository.getById(organizationId);
        ArgumentAssert.notNull(organization, "组织机构不能为空");
        positionUpdateDto.setType(organization.getOrganizationType());
    }

    /**
     * 构建修改条件
     *
     * @param position 职位信息
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2025-04-24
     */
    private void buildUpdateWrapper(Position position, LambdaUpdateWrapper<Position> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(Position::getId, position.getId());
    }

    /**
     * 修改模型转换
     *
     * @param positionUpdateDto 职位信息更新对象
     * @return Position
     * @author zhouxinlei
     * @since 2025-04-24
     */
    public Position convertUpdatePositionModel(PositionUpdateDTO positionUpdateDto) {
        ArgumentAssert.notNull(positionUpdateDto.getId(), "ID不能为空");
        return PositionConvert.INSTANCE.convertPosition(positionUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2025-04-24
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return positionRepository.removeById(id);
    }

    /**
     * Excel导入
     *
     * @param multipartFile 文件
     * @return Integer
     * @author zhouxinlei
     * @since 2025-04-24
     */
    @Override
    public Integer importExcel(MultipartFile multipartFile) {
        return 0;
    }

    /**
     * Excel导出
     *
     * @param positionDto 职位信息导出DTO
     * @param response    http response
     * @author zhouxinlei
     * @since 2025-04-24
     */
    @Override
    public void exportData(PositionDTO positionDto, HttpServletResponse response) {

    }
}
