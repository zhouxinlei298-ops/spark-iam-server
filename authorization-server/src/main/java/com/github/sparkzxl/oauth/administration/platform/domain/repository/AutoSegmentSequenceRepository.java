package com.github.sparkzxl.oauth.administration.platform.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.math.BigDecimal;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.AutoSegmentSequence;

/**
 * <p>
 * 自增序列 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
public interface AutoSegmentSequenceRepository extends IService<AutoSegmentSequence> {

    /**
     * 生成id
     *
     * @param type 业务类型
     * @return BigDecimal
     */
    BigDecimal getSegmentSequenceId(String type);

}
