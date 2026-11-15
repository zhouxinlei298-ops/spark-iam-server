package com.github.sparkzxl.oauth.administration.principal.interfaces;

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
import com.github.sparkzxl.oauth.administration.principal.application.model.JustAuthSourceOptionVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.SocialProviderService;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.JustAuthSourceAllowlist;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 社交供应商 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 17:23:16
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/social-provider")
@Api(tags = {"社交供应商管理"})
@RequiredArgsConstructor
public class SocialProviderController {

    private final SocialProviderService socialProviderService;
    private final JustAuthSourceAllowlist justAuthSourceAllowlist;

    /**
     * 查询Just认证来源列表。
     *
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "JustAuth source 可选项查询", httpMethod = "GET", response = JustAuthSourceOptionVO.class)
    @HttpRequestLog(value = "JustAuth source 可选项查询")
    @GetMapping("/justauth-sources")
    public List<JustAuthSourceOptionVO> listJustAuthSources() {
        return justAuthSourceAllowlist.allowedSources().stream()
                .map(source -> new JustAuthSourceOptionVO(source, justAuthSourceAllowlist.displayNameOf(source)))
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * 社交提供方分页查询。
     *
     * @param current           当前页
     * @param size              每页数量
     * @param socialProviderDto 社交提供方请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "社交供应商分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "社交供应商分页查询")
    @PostMapping("/page")
    public Page<SocialProviderVO> socialProviderPage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                     @RequestBody SocialProviderDTO socialProviderDto) {
        return socialProviderService.page(new Page<>(current, size), socialProviderDto);
    }

    /**
     * 查询社交提供方列表。
     *
     * @param socialProviderDto 社交提供方请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "社交供应商列表查询", httpMethod = "POST", response = SocialProviderVO.class)
    @HttpRequestLog(value = "社交供应商列表查询")
    @PostMapping("/list")
    public List<SocialProviderVO> socialProviderList(@RequestBody SocialProviderDTO socialProviderDto) {
        return socialProviderService.list(socialProviderDto);
    }

    /**
     * 获取社交提供方（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "社交供应商详情查询", httpMethod = "GET", response = SocialProviderVO.class)
    @HttpRequestLog(value = "社交供应商详情查询")
    @GetMapping("/getById")
    public SocialProviderVO getSocialProviderById(@RequestParam(value = "id") Long id) {
        return socialProviderService.getById(id);
    }

    /**
     * 保存社交提供方。
     *
     * @param socialProviderSaveDto 社交提供方保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "社交供应商新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "社交供应商新增")
    @PostMapping("/save")
    public Boolean saveSocialProvider(@Validated @RequestBody SocialProviderSaveDTO socialProviderSaveDto) {
        return socialProviderService.save(socialProviderSaveDto);
    }

    /**
     * 更新社交提供方。
     *
     * @param socialProviderUpdateDto 社交提供方更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "社交供应商修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "社交供应商修改")
    @PostMapping("/update")
    public Boolean updateSocialProvider(@Validated @RequestBody SocialProviderUpdateDTO socialProviderUpdateDto) {
        return socialProviderService.updateById(socialProviderUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "社交供应商删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "社交供应商删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return socialProviderService.deleteById(id);
    }

}
