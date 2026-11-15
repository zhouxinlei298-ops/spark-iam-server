package com.github.sparkzxl.oauth.administration.principal.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.mybatis.dto.DeleteDTO;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationTree;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.OrganizationService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 组织 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/organization")
@Api(tags = {"组织管理"})
@RequiredArgsConstructor
public class OrganizationController {

    private final OrganizationService organizationService;

    /**
     * 组织分页查询。
     *
     * @param current         当前页
     * @param size            每页数量
     * @param organizationDto 组织请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "组织分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "组织分页查询")
    @PostMapping("/page")
    public Page<OrganizationVO> organizationPage(@RequestParam(value = "current") Integer current,
                                                 @RequestParam(value = "size") Integer size,
                                                 @RequestBody OrganizationDTO organizationDto) {
        return organizationService.page(new Page<>(current, size), organizationDto);
    }

    /**
     * 查询组织列表。
     *
     * @param organizationDto 组织请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "组织列表查询", httpMethod = "POST", response = OrganizationVO.class)
    @HttpRequestLog(value = "组织列表查询")
    @PostMapping("/list")
    public List<OrganizationVO> organizationList(@RequestBody OrganizationDTO organizationDto) {
        return organizationService.listForManagement(organizationDto);
    }

    /**
     * 查询组织Recursive列表。
     *
     * @param organizationDto 组织请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "组织列递归表查询", httpMethod = "POST", response = OrganizationVO.class)
    @HttpRequestLog(value = "组织递归列表查询")
    @PostMapping("/recursive/list")
    public List<OrganizationVO> organizationRecursiveList(@RequestBody OrganizationDTO organizationDto) {
        return organizationService.organizationRecursiveList(organizationDto);
    }

    /**
     * 查询All父级ID列表。
     *
     * @param id 主键ID
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "所有的上级组织ID查询列表", httpMethod = "GET", response = Long.class)
    @HttpRequestLog(value = "所有的上级组织ID查询列表")
    @GetMapping("/allParentIdList")
    public List<Long> findAllParentIdList(@RequestParam(value = "id") Long id) {
        return organizationService.findAllParentIdListWithZero(id);
    }

    /**
     * 获取组织（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "组织详情查询", httpMethod = "GET", response = OrganizationVO.class)
    @HttpRequestLog(value = "组织详情查询")
    @GetMapping("/getById")
    public OrganizationVO getOrganizationById(@RequestParam(value = "id") Long id) {
        return organizationService.getById(id);
    }

    /**
     * 获取组织参数。
     *
     * @param organizationDto 组织请求参数
     * @return 结果对象
     */
    @ApiOperation(value = "根据参数查询组织详情", httpMethod = "POST", response = OrganizationVO.class)
    @HttpRequestLog(value = "根据参数查询组织详情")
    @PostMapping("/getByParam")
    public OrganizationVO getOrganizationByParam(@RequestBody OrganizationDTO organizationDto) {
        return organizationService.getByParam(organizationDto);
    }

    /**
     * 保存组织。
     *
     * @param organizationSaveDto 组织保存请求参数
     * @return 受影响行数
     */
    @ApiOperation(value = "组织新增", httpMethod = "POST", response = Long.class)
    @HttpRequestLog(value = "组织新增")
    @PostMapping("/save")
    public Long saveOrganization(@Validated @RequestBody OrganizationSaveDTO organizationSaveDto) {
        return organizationService.save(organizationSaveDto);
    }

    /**
     * 更新组织。
     *
     * @param organizationUpdateDto 组织更新请求参数
     * @return 受影响行数
     */
    @ApiOperation(value = "组织修改", httpMethod = "POST", response = Long.class)
    @HttpRequestLog(value = "组织修改")
    @PostMapping("/update")
    public Long updateOrganization(@Validated @RequestBody OrganizationUpdateDTO organizationUpdateDto) {
        return organizationService.updateById(organizationUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "组织删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "组织删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return organizationService.deleteById(id);
    }

    /**
     * 删除批量ID。
     *
     * @param deleteDto 删除请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "组织批量删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "组织批量删除")
    @DeleteMapping("/deleteByIds")
    public Boolean deleteBatchByIds(@RequestBody DeleteDTO<Long> deleteDto) {
        return organizationService.deleteBatchByIds(deleteDto);
    }

    /**
     * 数量。
     *
     * @param organizationDto 组织请求参数
     * @return 数量
     */
    @ApiOperation(value = "组织统计查询", httpMethod = "POST", response = Long.class)
    @HttpRequestLog(value = "组织统计查询")
    @PostMapping("/count")
    public Long count(@RequestBody OrganizationDTO organizationDto) {
        return organizationService.count(organizationDto);
    }

    /**
     * 查询组织树。
     *
     * @param organizationDto 组织请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "组织树查询", httpMethod = "POST", response = OrganizationTree.class)
    @HttpRequestLog(value = "组织批量删除")
    @PostMapping("/tree")
    public List<OrganizationTree> findOrganizationTree(@RequestBody OrganizationDTO organizationDto) {
        return organizationService.findOrganizationTree(organizationDto);
    }

    /**
     * 查询组织Full树。
     *
     * @param organizationType 组织类型参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "全量组织树查询", httpMethod = "GET", response = OrganizationTree.class)
    @HttpRequestLog(value = "全量组织树查询")
    @GetMapping("/fullTree")
    public List<OrganizationTree> findOrganizationFullTree(@RequestParam(value = "organizationType", required = false) String organizationType) {
        return organizationService.findOrganizationFullTree(organizationType);
    }

}
