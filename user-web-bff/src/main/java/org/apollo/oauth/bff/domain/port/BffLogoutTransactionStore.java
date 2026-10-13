package org.apollo.oauth.bff.domain.port;

import java.time.Duration;

/**
 * <p>
 * 独立于登录会话的浏览器绑定退出状态存储
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @see org.apollo.oauth.bff.application.service.BffLogoutApplicationService
 * @since 2026-10-09
 */
public interface BffLogoutTransactionStore {

    /**
     * 保存短期退出状态，不存储 Token、结果或返回地址。
     *
     * @param state          高熵退出状态，必须全局唯一
     * @param browserBinding 高熵浏览器绑定值
     * @param ttl            状态有效期
     * @throws IllegalStateException 状态冲突或存储未确认成功时抛出
     */
    void save(String state, String browserBinding, Duration ttl);

    /**
     * 原子校验并消费退出状态，错误浏览器不能删除其他浏览器的事务。
     *
     * @param state          待验证的退出状态
     * @param browserBinding 当前浏览器绑定值
     * @return 状态尚未过期且绑定匹配时返回 true，缺失、过期或重放时返回 false
     */
    boolean consume(String state, String browserBinding);
}
