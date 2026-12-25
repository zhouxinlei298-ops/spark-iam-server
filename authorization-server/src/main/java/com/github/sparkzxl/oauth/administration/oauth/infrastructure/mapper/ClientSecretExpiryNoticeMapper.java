package com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ClientSecretExpiryNotice;

/**
 * <p>
 * 客户端密钥到期提醒台账 Mapper 接口
 * </p>
 *
 * <p>占位插入由 MyBatis-Plus {@code insert()} 承担（唯一键冲突抛 DuplicateKeyException）；
 * 这里只放需要把 attempt_count 原子加一的收尾更新。表已按平台级全局表登记
 * {@code ignore-table}，无隐式租户条件。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-24
 */
@Mapper
public interface ClientSecretExpiryNoticeMapper extends BaseMapper<ClientSecretExpiryNotice> {

    /**
     * 发送成功收尾：状态置 SENT、尝试次数加一并记录发送时间。
     *
     * @param id         台账主键
     * @param notifiedAt 发送成功时间
     * @param now        当前时间
     * @return 受影响行数
     */
    @Update("UPDATE sys_client_secret_expiry_notice SET status = 'SENT', "
            + "attempt_count = attempt_count + 1, notified_at = #{notifiedAt}, updated_at = #{now} "
            + "WHERE id = #{id}")
    int markSent(@Param("id") Long id,
                 @Param("notifiedAt") LocalDateTime notifiedAt,
                 @Param("now") LocalDateTime now);

    /**
     * 发送失败收尾：状态置 FAILED、尝试次数加一，留待下一轮在尝试上限内重试。
     *
     * @param id  台账主键
     * @param now 当前时间
     * @return 受影响行数
     */
    @Update("UPDATE sys_client_secret_expiry_notice SET status = 'FAILED', "
            + "attempt_count = attempt_count + 1, updated_at = #{now} WHERE id = #{id}")
    int markFailed(@Param("id") Long id, @Param("now") LocalDateTime now);
}
