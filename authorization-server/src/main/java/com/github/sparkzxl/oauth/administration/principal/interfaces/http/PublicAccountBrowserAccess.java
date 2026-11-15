package com.github.sparkzxl.oauth.administration.principal.interfaces.http;

import org.springframework.http.ResponseEntity;

import javax.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.Optional;

/**
 * 公开账号 HTTP 浏览器证明适配契约；控制器不依赖基础设施实现。
 * 应用状态转换仍由应用服务执行，Servlet 类型仅用于 HTTP 适配边界。
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
public interface PublicAccountBrowserAccess {
    /**
     * 初始化新流程的浏览器证明。
     *
     * @param request  当前 HTTP 请求，提供浏览器 Cookie 与独立证明头
     * @param response 待处理的 HTTP 响应
     * @param tenant   已验证的租户标识
     * @param purpose  固定入口用途
     * @param idField  响应中保存新流程标识的字段名
     * @return 附带浏览器绑定的响应；初始化失败返回固定拒绝响应
     */
    ResponseEntity<Map<String, Object>> initialize(HttpServletRequest request,
                                                   ResponseEntity<Map<String, Object>> response,
                                                   String tenant,
                                                   String purpose,
                                                   String idField);
    /**
     * 原子消费当前动作证明，拒绝时返回空。
     *
     * @param request 当前 HTTP 请求，提供浏览器 Cookie 与独立证明头
     * @param id      服务端流程标识
     * @param tenant  已验证的租户标识
     * @param purpose 固定入口用途
     * @param action  受流程状态限制的动作
     * @return 授权成功时返回后继证明；校验或竞争失败返回空
     */
    Optional<Map<String, Object>> authorize(HttpServletRequest request,
                                            String id,
                                            String tenant,
                                            String purpose,
                                            String action);
    /**
     * 恢复动作证明或已提交的最小结果，不执行账号写入或验证码投递。
     *
     * @param request 当前 HTTP 请求，提供浏览器 Cookie 与独立证明头
     * @param id      服务端流程标识
     * @param tenant  已验证的租户标识
     * @param purpose 固定入口用途
     * @param action  受流程状态限制的动作
     * @return 恢复的动作证明或已提交结果分类；拒绝时返回固定错误响应
     */
    ResponseEntity<Map<String, Object>> recover(HttpServletRequest request,
                                                String id,
                                                String tenant,
                                                String purpose,
                                                String action);
    /**
     * 向非终态响应附加后继证明。
     *
     * @param response 待处理的 HTTP 响应
     * @param grant    本次动作产生的后继证明
     * @return 附带允许交付证明的响应；已提交或等待撤销时不附加写入许可
     */
    ResponseEntity<Map<String, Object>> finish(ResponseEntity<Map<String, Object>> response,
                                               Map<String, Object> grant);
    /**
     * 生成不携带凭证的固定拒绝响应。
     *
     * @param status 公开拒绝响应的 HTTP 状态码
     * @return 不包含凭据和内部失败详情的拒绝响应
     */
    ResponseEntity<Map<String, Object>> reject(int status);
}
