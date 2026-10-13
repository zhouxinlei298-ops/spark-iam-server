package org.apollo.oauth.administration.platform.interfaces;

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
import org.apollo.oauth.administration.platform.application.model.LoginLogDTO;
import org.apollo.oauth.administration.platform.application.model.LoginLogSaveDTO;
import org.apollo.oauth.administration.platform.application.model.LoginLogUpdateDTO;
import org.apollo.oauth.administration.platform.application.model.LoginLogVO;
import org.apollo.oauth.administration.platform.application.model.MyLoginLogVO;
import org.apollo.oauth.administration.platform.application.service.LoginLogService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 登录日志 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/login-log")
@Api(tags = {"登录日志管理"})
@RequiredArgsConstructor
public class LoginLogController {

    private final LoginLogService loginLogService;

    /**
     * 登录日志分页查询。
     *
     * @param current     当前页
     * @param size        每页数量
     * @param loginLogDto 登录日志请求参数
     * @return 分页结果
     */
    @ApiOperation(value = "登录日志分页查询", httpMethod = "POST", response = Page.class)
    @ApiImplicitParams({
            @ApiImplicitParam(name = "current", value = "当前页", dataType = "int", example = "1"),
            @ApiImplicitParam(name = "size", value = "分页显示数量", dataType = "int", example = "10"),
    })
    @HttpRequestLog(value = "登录日志分页查询")
    @PostMapping("/page")
    public Page<LoginLogVO> loginLogPage(@RequestParam(value = "current") Integer current,
                                         @RequestParam(value = "size") Integer size,
                                         @RequestBody LoginLogDTO loginLogDto) {
        return loginLogService.page(new Page<>(current, size), loginLogDto);
    }

    /**
     * 查询登录日志列表。
     *
     * @param loginLogDto 登录日志请求参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "登录日志列表查询", httpMethod = "POST", response = LoginLogVO.class)
    @HttpRequestLog(value = "登录日志列表查询")
    @PostMapping("/list")
    public List<LoginLogVO> loginLogList(@RequestBody LoginLogDTO loginLogDto) {
        return loginLogService.list(loginLogDto);
    }

    /**
     * 查询最近登录日志列表。
     *
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation(value = "登录日志列表查询", httpMethod = "POST", response = LoginLogVO.class)
    @HttpRequestLog(value = "登录日志列表查询")
    @GetMapping("/lastList")
    public List<MyLoginLogVO> lastLoginLogList() {
        return loginLogService.lastLoginLogList();
    }

    /**
     * 获取登录日志（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    @ApiOperation(value = "登录日志详情查询", httpMethod = "GET", response = LoginLogVO.class)
    @HttpRequestLog(value = "登录日志详情查询")
    @GetMapping("/getById")
    public LoginLogVO getLoginLogById(@RequestParam(value = "id") Long id) {
        return loginLogService.getById(id);
    }

    /**
     * 保存登录日志。
     *
     * @param loginLogSaveDto 登录日志保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "登录日志新增", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "登录日志新增")
    @PostMapping("/save")
    public Boolean saveLoginLog(@Validated @RequestBody LoginLogSaveDTO loginLogSaveDto) {
        return loginLogService.save(loginLogSaveDto);
    }

    /**
     * 更新登录日志。
     *
     * @param loginLogUpdateDto 登录日志更新请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "登录日志修改", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "登录日志修改")
    @PostMapping("/update")
    public Boolean updateLoginLog(@Validated @RequestBody LoginLogUpdateDTO loginLogUpdateDto) {
        return loginLogService.updateById(loginLogUpdateDto);
    }

    /**
     * 删除（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation(value = "登录日志删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "登录日志删除")
    @DeleteMapping("/delete")
    public Boolean deleteById(@RequestParam(value = "id") Long id) {
        return loginLogService.deleteById(id);
    }

    /**
     * 删除批量ID。
     *
     * @param deleteDto 删除请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "登录日志批量删除", httpMethod = "DELETE", response = Boolean.class)
    @HttpRequestLog(value = "登录日志批量删除")
    @DeleteMapping("/deleteByIds")
    public Boolean deleteBatchByIds(@RequestBody DeleteDTO<Long> deleteDto) {
        return loginLogService.deleteBatchByIds(deleteDto);
    }
}
