package com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.SmsRecord;

/**
 * 短信消息记录 Mapper 接口
 *
 * @author zhouxinlei
 * @since 2024-10-09 10:19:32
 */
@Mapper
public interface SmsRecordMapper extends BaseMapper<SmsRecord> {

}
