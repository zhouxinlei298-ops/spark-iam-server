package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.SmsRecordRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.SmsRecord;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.SmsRecordMapper;
import org.springframework.stereotype.Repository;

/**
 * 短信消息记录 仓储实现类
 *
 * @author zhouxinlei
 * @since 2024-10-09 10:19:46
 */
@Repository
public class SmsRecordRepositoryImpl extends ServiceImpl<SmsRecordMapper, SmsRecord> implements SmsRecordRepository {

}
