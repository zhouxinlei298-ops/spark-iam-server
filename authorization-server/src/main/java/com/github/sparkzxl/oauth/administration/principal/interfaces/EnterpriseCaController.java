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
import com.github.sparkzxl.oauth.administration.principal.application.model.EnterpriseCaDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.EnterpriseCaSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.EnterpriseCaUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.EnterpriseCaVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.EnterpriseCaService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 企业CA信息表 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-08-26
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/enterprise-ca")
@Api(tags = {"企业CA信息表管理"})
@RequiredArgsConstructor
public class EnterpriseCaController {

    private final EnterpriseCaService enterpriseCaService;

    /**
     * 企业CA分页查询。
     *
     * @param current         当前页
     * @param size            每页数量
     * @param enterpriseCaDto 企业CA请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "企业CA信息表分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "企业CA信息表分页查询")
    @PostMapping("/page")
    public Page<EnterpriseCaVO> enterpriseCaPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                 @RequestBody EnterpriseCaDTO enterpriseCaDto) {
        return enterpriseCaService.page(new Page<>(current, size), enterpriseCaDto);
    }

    /**
     * 查询企业CA列表。
     *
     * @param enterpriseCaDto 企业CA请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "企业CA信息表列表查询", httpMethod = "POST", response = EnterpriseCaVO.class)
    @HttpRequestLog(value = "企业CA信息表列表查询")
    @PostMapping("/list")
    public List<EnterpriseCaVO> enterpriseCaList(@RequestBody EnterpriseCaDTO enterpriseCaDto) {
        return enterpriseCaService.list(enterpriseCaDto);
    }

    /**
     * 获取企业CA（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "企业CA信息表详情查询", httpMethod = "GET", response = EnterpriseCaVO.class)
    @HttpRequestLog(value = "企业CA信息表详情查询")
    @GetMapping("/getById")
    public EnterpriseCaVO getEnterpriseCaById(@RequestParam(value = "id") Long id) {
        return enterpriseCaService.getById(id);
    }

    /**
     * 获取企业认证社交编码。
     *
     * @param socialCode 社交编码参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "根据社会统一信用代码查询企业CA信息", httpMethod = "GET", response = EnterpriseCaVO.class)
    @HttpRequestLog(value = "根据社会统一信用代码查询企业CA信息")
    @GetMapping("/getBySocialCode")
    public List<EnterpriseCaVO> getEnterpriseAuthBySocialCode(@RequestParam(value = "socialCode") String socialCode) {
        return enterpriseCaService.getEnterpriseAuthBySocialCode(socialCode);
    }

    /**
     * insideGetOne参数。
     *
     * @param enterpriseCaDTO 企业CA请求参数
     * @return 结果对象
     */
    @ApiOperation(value = "RPC-条件查询项企业CA信息", httpMethod = "POST", response = EnterpriseCaVO.class)
    @HttpRequestLog(value = "RPC-条件查询项企业CA信息")
    @PostMapping("/rpc/getByParam")
    public EnterpriseCaVO insideGetOneByParam(@RequestBody EnterpriseCaDTO enterpriseCaDTO) {
        return enterpriseCaService.insideGetOneByParam(enterpriseCaDTO);
    }

    /**
     * 保存企业CA。
     *
     * @param enterpriseCaSaveDto 企业CA保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "企业CA信息表新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "企业CA信息表新增")
    @PostMapping("/save")
    public Boolean saveEnterpriseCa(@Validated @RequestBody EnterpriseCaSaveDTO enterpriseCaSaveDto) {
        return enterpriseCaService.save(enterpriseCaSaveDto);
    }

    /**
     * 更新企业CA。
     *
     * @param enterpriseCaUpdateDto 企业CA更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "企业CA信息表修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "企业CA信息表修改")
    @PostMapping("/update")
    public Boolean updateEnterpriseCa(@Validated @RequestBody EnterpriseCaUpdateDTO enterpriseCaUpdateDto) {
        return enterpriseCaService.updateById(enterpriseCaUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "企业CA信息表删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "企业CA信息表删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return enterpriseCaService.deleteById(id);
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
        return enterpriseCaService.importExcel(multipartFile);
    }

    /**
     * Excel导出
     *
     * @param enterpriseCaDto 企业CA信息表导出DTO
     * @param response        响应参数
     */
    @ApiOperation(value = "Excel导出", httpMethod = "POST", response = Integer.class)
    @RequestMapping(value = "/export", method = RequestMethod.POST, produces = "application/octet-stream")
    public void exportData(@RequestBody EnterpriseCaDTO enterpriseCaDto, HttpServletResponse response) {
        enterpriseCaService.exportData(enterpriseCaDto, response);
    }

}
