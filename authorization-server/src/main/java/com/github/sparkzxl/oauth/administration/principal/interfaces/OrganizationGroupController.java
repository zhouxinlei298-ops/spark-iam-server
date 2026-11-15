package com.github.sparkzxl.oauth.administration.principal.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationGroupDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationGroupSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationGroupUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationGroupVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.OrganizationGroupService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 组织类别 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-12-10
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/organization-group")
@Api(tags = {"组织类别管理"})
@RequiredArgsConstructor
public class OrganizationGroupController {

    private final OrganizationGroupService organizationGroupService;

    /**
     * 组织组分页查询。
     *
     * @param current              当前页
     * @param size                 每页数量
     * @param organizationGroupDto 组织组请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "组织类别分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "组织类别分页查询")
    @PostMapping("/page")
    public Page<OrganizationGroupVO> organizationGroupPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                           @RequestBody OrganizationGroupDTO organizationGroupDto) {
        return organizationGroupService.page(new Page<>(current, size), organizationGroupDto);
    }

    /**
     * 查询组织组列表。
     *
     * @param organizationGroupDto 组织组请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "组织类别列表查询", httpMethod = "POST", response = OrganizationGroupVO.class)
    @HttpRequestLog(value = "组织类别列表查询")
    @PostMapping("/list")
    public List<OrganizationGroupVO> organizationGroupList(@RequestBody OrganizationGroupDTO organizationGroupDto) {
        return organizationGroupService.listForManagement(organizationGroupDto);
    }

    /**
     * 获取组织组（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "组织类别详情查询", httpMethod = "GET", response = OrganizationGroupVO.class)
    @HttpRequestLog(value = "组织类别详情查询")
    @GetMapping("/getById")
    public OrganizationGroupVO getOrganizationGroupById(@RequestParam(value = "id") Long id) {
        return organizationGroupService.getById(id);
    }

    /**
     * 保存组织组。
     *
     * @param organizationGroupSaveDto 组织组保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "组织类别新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "组织类别新增")
    @PostMapping("/save")
    public Boolean saveOrganizationGroup(@Validated @RequestBody OrganizationGroupSaveDTO organizationGroupSaveDto) {
        return organizationGroupService.save(organizationGroupSaveDto);
    }

    /**
     * 更新组织组。
     *
     * @param organizationGroupUpdateDto 组织组更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "组织类别修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "组织类别修改")
    @PostMapping("/update")
    public Boolean updateOrganizationGroup(@Validated @RequestBody OrganizationGroupUpdateDTO organizationGroupUpdateDto) {
        return organizationGroupService.updateById(organizationGroupUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "组织类别删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "组织类别删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return organizationGroupService.deleteById(id);
    }

    /**
     * Excel导入
     *
     * @param multipartFile 文件
     * @return Integer
     */
    @ApiOperation(value = "Excel导入", httpMethod = "POST", response = Integer.class)
    @PostMapping("/import")
    public Integer importData(@RequestParam("file") MultipartFile multipartFile) {
        return organizationGroupService.importExcel(multipartFile);
    }

    /**
     * Excel导出
     *
     * @param organizationGroupDto 组织类别导出DTO
     * @param response             响应参数
     */
    @ApiOperation(value = "Excel导出", httpMethod = "POST", response = Integer.class)
    @RequestMapping(value = "/export", method = RequestMethod.POST, produces = "application/octet-stream")
    public void exportData(@RequestBody OrganizationGroupDTO organizationGroupDto, HttpServletResponse response) {
        organizationGroupService.exportData(organizationGroupDto, response);
    }

}
