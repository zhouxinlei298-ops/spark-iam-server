package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.DateUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.math.BigDecimal;
import java.util.Date;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.AutoSegmentSequenceRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.AutoSegmentSequence;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.AutoSegmentSequenceMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 自增序列 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Repository
public class AutoSegmentSequenceRepositoryImpl extends ServiceImpl<AutoSegmentSequenceMapper, AutoSegmentSequence> implements AutoSegmentSequenceRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public BigDecimal getSegmentSequenceId(String type) {
        AutoSegmentSequence autoSegmentSequence = baseMapper.selectOne(new LambdaQueryWrapper<AutoSegmentSequence>()
                .eq(AutoSegmentSequence::getType, type));
        String currentDate = DateUtil.format(new Date(), DatePattern.PURE_DATE_PATTERN);
        BigDecimal maxIdDecimal = new BigDecimal(autoSegmentSequence.getMaxId().toString());
        BigDecimal stepDecimal = new BigDecimal(autoSegmentSequence.getStep().toString());
        BigDecimal sumDecimal = maxIdDecimal.add(stepDecimal);
        String maxIdStr = currentDate.concat(sumDecimal.toString());
        long maxId = Long.parseLong(maxIdStr);
        autoSegmentSequence.setMaxId(sumDecimal.longValue());
        baseMapper.updateById(autoSegmentSequence);
        return new BigDecimal(maxId);
    }
}
