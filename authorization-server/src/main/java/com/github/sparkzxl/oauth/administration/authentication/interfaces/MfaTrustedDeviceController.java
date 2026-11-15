package com.github.sparkzxl.oauth.administration.authentication.interfaces;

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
import com.github.sparkzxl.oauth.administration.authentication.application.model.MfaTrustedDeviceDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.MfaTrustedDeviceSaveDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.MfaTrustedDeviceUpdateDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.MfaTrustedDeviceVO;
import com.github.sparkzxl.oauth.administration.authentication.application.service.MfaTrustedDeviceService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * MFA可信设备凭证 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/application/mfa-trusted-device")
@Api(tags = {"MFA可信设备凭证管理"})
@RequiredArgsConstructor
public class MfaTrustedDeviceController {

    private final MfaTrustedDeviceService mfaTrustedDeviceService;

    /**
     * MFA可信设备分页查询。
     *
     * @param current             当前页
     * @param size                每页数量
     * @param mfaTrustedDeviceDto MFA可信设备请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "MFA可信设备凭证分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "MFA可信设备凭证分页查询")
    @PostMapping("/page")
    public Page<MfaTrustedDeviceVO> mfaTrustedDevicePage(@RequestParam(value = "current") Integer current, @RequestParam(value = "size") Integer size,
                                                         @RequestBody MfaTrustedDeviceDTO mfaTrustedDeviceDto) {
        return mfaTrustedDeviceService.page(new Page<>(current, size), mfaTrustedDeviceDto);
    }

    /**
     * 查询MFA可信设备列表。
     *
     * @param mfaTrustedDeviceDto MFA可信设备请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "MFA可信设备凭证列表查询", httpMethod = "POST", response = MfaTrustedDeviceVO.class)
    @HttpRequestLog(value = "MFA可信设备凭证列表查询")
    @PostMapping("/list")
    public List<MfaTrustedDeviceVO> mfaTrustedDeviceList(@RequestBody MfaTrustedDeviceDTO mfaTrustedDeviceDto) {
        return mfaTrustedDeviceService.list(mfaTrustedDeviceDto);
    }

    /**
     * 获取MFA可信设备（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "MFA可信设备凭证详情查询", httpMethod = "GET", response = MfaTrustedDeviceVO.class)
    @HttpRequestLog(value = "MFA可信设备凭证详情查询")
    @GetMapping("/getById")
    public MfaTrustedDeviceVO getMfaTrustedDeviceById(@RequestParam(value = "id") Long id) {
        return mfaTrustedDeviceService.getById(id);
    }

    /**
     * 保存MFA可信设备。
     *
     * @param mfaTrustedDeviceSaveDto MFA可信设备保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "MFA可信设备凭证新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "MFA可信设备凭证新增")
    @PostMapping("/save")
    public Boolean saveMfaTrustedDevice(@Validated @RequestBody MfaTrustedDeviceSaveDTO mfaTrustedDeviceSaveDto) {
        return mfaTrustedDeviceService.save(mfaTrustedDeviceSaveDto);
    }

    /**
     * 更新MFA可信设备。
     *
     * @param mfaTrustedDeviceUpdateDto MFA可信设备更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "MFA可信设备凭证修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "MFA可信设备凭证修改")
    @PostMapping("/update")
    public Boolean updateMfaTrustedDevice(@Validated @RequestBody MfaTrustedDeviceUpdateDTO mfaTrustedDeviceUpdateDto) {
        return mfaTrustedDeviceService.updateById(mfaTrustedDeviceUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "MFA可信设备凭证删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "MFA可信设备凭证删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return mfaTrustedDeviceService.deleteById(id);
    }

    /**
     * 撤销可信设备。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "撤销MFA可信设备凭证（置revoked_at，区别于删除）", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "撤销MFA可信设备凭证")
    @PostMapping("/revoke")
    public Boolean revokeTrustedDevice(@RequestParam(value = "id") Long id) {
        return mfaTrustedDeviceService.revoke(id);
    }
}
