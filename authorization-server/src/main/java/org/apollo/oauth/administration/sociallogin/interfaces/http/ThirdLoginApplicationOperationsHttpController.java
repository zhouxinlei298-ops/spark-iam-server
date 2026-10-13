package org.apollo.oauth.administration.sociallogin.interfaces.http;

import com.github.sparkzxl.web.annotation.ResponseResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginApplicationCommand;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginApplicationOperations;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginApplicationResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 第三方登录应用操作 HTTP 接口。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/api/v1")
@RequiredArgsConstructor
public class ThirdLoginApplicationOperationsHttpController {

    private final ThirdLoginApplicationOperations operations;

    /**
     * 保存。
     *
     * @param command 命令参数
     * @return 处理结果
     */
    @PostMapping("/third-login-applications:save")
    public ThirdLoginApplicationResult save(@RequestBody ThirdLoginApplicationCommand command) {
        return operations.save(command);
    }
}
