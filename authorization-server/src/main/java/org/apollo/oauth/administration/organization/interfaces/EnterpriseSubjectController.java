package org.apollo.oauth.administration.organization.interfaces;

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
import org.apollo.oauth.administration.organization.application.model.EnterpriseSubjectDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseSubjectSaveDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseSubjectUpdateDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseSubjectVO;
import org.apollo.oauth.administration.organization.application.service.EnterpriseSubjectService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 企业基本户信息 前端控制器
 * </p>
 *
 * @author lxy
 * @since 2024-09-03
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/enterprise-subject")
@Api(tags = {"企业基本户信息管理"})
@RequiredArgsConstructor
public class EnterpriseSubjectController {

    private final EnterpriseSubjectService enterpriseSubjectService;

    /**
     * 企业主体分页查询。
     *
     * @param current              当前页
     * @param size                 每页数量
     * @param enterpriseSubjectDto 企业主体请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "企业基本户信息分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "企业基本户信息分页查询")
    @PostMapping("/page")
    public Page<EnterpriseSubjectVO> enterpriseSubjectPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                           @RequestBody EnterpriseSubjectDTO enterpriseSubjectDto) {
        return enterpriseSubjectService.page(new Page<>(current, size), enterpriseSubjectDto);
    }

    /**
     * 查询企业主体列表。
     *
     * @param enterpriseSubjectDto 企业主体请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "企业基本户信息列表查询", httpMethod = "POST", response = EnterpriseSubjectVO.class)
    @HttpRequestLog(value = "企业基本户信息列表查询")
    @PostMapping("/list")
    public List<EnterpriseSubjectVO> enterpriseSubjectList(@RequestBody EnterpriseSubjectDTO enterpriseSubjectDto) {
        return enterpriseSubjectService.list(enterpriseSubjectDto);
    }

    /**
     * 获取企业主体（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "企业基本户信息详情查询", httpMethod = "GET", response = EnterpriseSubjectVO.class)
    @HttpRequestLog(value = "企业基本户信息详情查询")
    @GetMapping("/getById")
    public EnterpriseSubjectVO getEnterpriseSubjectById(@RequestParam(value = "id") Long id) {
        return enterpriseSubjectService.getById(id);
    }

    /**
     * get（按编码）。
     *
     * @param code 编码参数
     * @return 结果对象
     */
    @ApiOperation(value = "企业基本户信息详情查询", httpMethod = "GET", response = EnterpriseSubjectVO.class)
    @HttpRequestLog(value = "企业基本户信息详情查询")
    @GetMapping("/getByCode")
    public EnterpriseSubjectVO getByCode(@RequestParam(value = "socialCreditCode") String code) {
        return enterpriseSubjectService.getByCode(code);
    }

    /**
     * 保存企业主体。
     *
     * @param enterpriseSubjectSaveDto 企业主体保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "企业基本户信息新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "企业基本户信息新增")
    @PostMapping("/save")
    public Boolean saveEnterpriseSubject(@Validated @RequestBody EnterpriseSubjectSaveDTO enterpriseSubjectSaveDto) {
        return enterpriseSubjectService.save(enterpriseSubjectSaveDto);
    }

    /**
     * 更新企业主体。
     *
     * @param enterpriseSubjectUpdateDto 企业主体更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "企业基本户信息修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "企业基本户信息修改")
    @PostMapping("/update")
    public Boolean updateEnterpriseSubject(@Validated @RequestBody EnterpriseSubjectUpdateDTO enterpriseSubjectUpdateDto) {
        return enterpriseSubjectService.updateById(enterpriseSubjectUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "企业基本户信息删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "企业基本户信息删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return enterpriseSubjectService.deleteById(id);
    }

    /**
     * Excel导入
     *
     * @param multipartFile: 文件
     * @return Integer
     */
    @ApiOperation(value = "Excel导入", httpMethod = "POST", response = Integer.class)
    @PostMapping("/import")
    public Integer importData(@RequestParam("file") MultipartFile multipartFile) {
        return enterpriseSubjectService.importExcel(multipartFile);
    }

    /**
     * Excel导出
     *
     * @param enterpriseSubjectDto 企业基本户信息导出DTO
     * @param response             响应参数
     */
    @ApiOperation(value = "Excel导出", httpMethod = "POST", response = Integer.class)
    @RequestMapping(value = "/export", method = RequestMethod.POST, produces = "application/octet-stream")
    public void exportData(@RequestBody EnterpriseSubjectDTO enterpriseSubjectDto, HttpServletResponse response) {
        enterpriseSubjectService.exportData(enterpriseSubjectDto, response);
    }

}
