package org.apollo.oauth.administration.organization.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.organization.application.model.EnterpriseAuthDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseAuthSaveDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseAuthUpdateDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseAuthVO;
import org.apollo.oauth.administration.organization.application.service.EnterpriseAuthService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 企业认证信息 前端控制器
 * </p>
 *
 * @author lianghaibo
 * @since 2023-11-14
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/enterprise_auth")
@Api(tags = {"企业认证信息管理"})
@RequiredArgsConstructor
public class EnterpriseAuthController {

    private final EnterpriseAuthService enterpriseAuthService;

    /**
     * 企业认证分页查询。
     *
     * @param current           当前页
     * @param size              每页数量
     * @param enterpriseAuthDto 企业认证请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "企业认证信息分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "企业认证信息分页查询")
    @PostMapping("/page")
    public Page<EnterpriseAuthVO> enterpriseAuthPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                     @RequestBody EnterpriseAuthDTO enterpriseAuthDto) {
        return enterpriseAuthService.page(new Page<>(current, size), enterpriseAuthDto);
    }

    /**
     * 查询企业认证列表。
     *
     * @param enterpriseAuthDto 企业认证请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "企业认证信息列表查询", httpMethod = "POST", response = EnterpriseAuthVO.class)
    @HttpRequestLog(value = "企业认证信息列表查询")
    @PostMapping("/list")
    public List<EnterpriseAuthVO> enterpriseAuthList(@RequestBody EnterpriseAuthDTO enterpriseAuthDto) {
        return enterpriseAuthService.list(enterpriseAuthDto);
    }

    /**
     * 获取企业认证（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "企业认证信息详情查询", httpMethod = "GET", response = EnterpriseAuthVO.class)
    @HttpRequestLog(value = "企业认证信息详情查询")
    @GetMapping("/getById")
    public EnterpriseAuthVO getEnterpriseAuthById(@RequestParam(value = "id") Long id) {
        return enterpriseAuthService.getById(id);
    }

    /**
     * 获取企业认证社交编码。
     *
     * @param socialCode 社交编码参数
     * @return 结果对象
     */
    @ApiOperation(value = "企业认证信息详情查询", httpMethod = "GET", response = EnterpriseAuthVO.class)
    @HttpRequestLog(value = "企业认证信息详情查询")
    @GetMapping("/getBySocialCode")
    public EnterpriseAuthVO getEnterpriseAuthBySocialCode(@RequestParam(value = "socialCode") String socialCode) {
        return enterpriseAuthService.getBySocialCode(socialCode);
    }

    /**
     * 获取企业认证列表社交编码。
     *
     * @param socialCode 社交编码参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "企业认证信息详情查询", httpMethod = "GET", response = EnterpriseAuthVO.class)
    @HttpRequestLog(value = "企业认证信息详情查询")
    @GetMapping("/getEnterpriseAuthListBySocialCode")
    public List<EnterpriseAuthVO> getEnterpriseAuthListBySocialCode(@RequestParam(value = "socialCode") String socialCode) {
        return enterpriseAuthService.getEnterpriseAuthListBySocialCode(socialCode);
    }

    /**
     * 获取企业认证（按用户ID）。
     *
     * @param userId 用户ID
     * @return 结果对象
     */
    @ApiOperation(value = "企业认证信息详情查询", httpMethod = "GET", response = EnterpriseAuthVO.class)
    @HttpRequestLog(value = "企业认证信息详情查询")
    @GetMapping("/getByUserId")
    public EnterpriseAuthVO getEnterpriseAuthByUserId(@RequestParam(value = "userId") Long userId) {
        return enterpriseAuthService.getByUserId(userId);
    }

    /**
     * 获取企业认证列表（按用户ID）。
     *
     * @param userId 用户ID
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "企业认证信息详情查询", httpMethod = "GET", response = EnterpriseAuthVO.class)
    @HttpRequestLog(value = "企业认证信息详情查询")
    @GetMapping("/getListByUserId")
    public List<EnterpriseAuthVO> getEnterpriseAuthListByUserId(@RequestParam(value = "userId") Long userId) {
        return enterpriseAuthService.getEnterpriseAuthListByUserId(userId);
    }

    /**
     * 保存企业认证。
     *
     * @param enterpriseAuthSaveDto 企业认证保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "企业认证信息新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "企业认证信息新增")
    @PostMapping("/save")
    public Boolean saveEnterpriseAuth(@Validated @RequestBody EnterpriseAuthSaveDTO enterpriseAuthSaveDto) {
        return enterpriseAuthService.save(enterpriseAuthSaveDto);
    }

    /**
     * 更新企业认证。
     *
     * @param enterpriseAuthUpdateDto 企业认证更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "企业认证信息修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "企业认证信息修改")
    @PostMapping("/update")
    public Boolean updateEnterpriseAuth(@Validated @RequestBody EnterpriseAuthUpdateDTO enterpriseAuthUpdateDto) {
        return enterpriseAuthService.updateById(enterpriseAuthUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "企业认证信息删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "企业认证信息删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return enterpriseAuthService.deleteById(id);
    }

}
