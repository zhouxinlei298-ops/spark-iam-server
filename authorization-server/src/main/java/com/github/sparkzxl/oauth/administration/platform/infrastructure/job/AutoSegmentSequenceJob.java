package com.github.sparkzxl.oauth.administration.platform.infrastructure.job;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.AutoSegmentSequenceRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.AutoSegmentSequence;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 定时任务
 *
 * @author zhouxinlei
 * @since 2025-01-15 14:08:07
 */
@Component
public class AutoSegmentSequenceJob {

    @Autowired
    private AutoSegmentSequenceRepository autoSegmentSequenceRepository;

    /**
     * 更新AutoSegmentSequence。
     *
     */
    @Scheduled(cron = "0 0 0 * * ?")
    public void updateAutoSegmentSequence() {
        LambdaUpdateWrapper<AutoSegmentSequence> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        lambdaUpdateWrapper.set(AutoSegmentSequence::getMaxId, 100);
        autoSegmentSequenceRepository.update(lambdaUpdateWrapper);
    }
}
