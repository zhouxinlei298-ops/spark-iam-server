package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.entity.OptRecordLog;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.OperateLogDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OperateLogVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OperateLog;

/**
 * Operate日志服务。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
public interface OperateLogService {

    /**
     * 分页。
     *
     * @param page  分页参数
     * @param query 查询参数
     * @return 分页结果
     */
    Page<OperateLogVO> page(Page<OperateLog> page, OperateLogDTO query);

    /**
     * 列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    List<OperateLogVO> list(OperateLogDTO query);

    /**
     * get（按主键）。
     *
     * @param id 主键ID
     * @return 结果对象
     */
    OperateLogVO getById(Long id);

    /**
     * 记录。
     *
     * @param record 记录参数
     */
    void record(OptRecordLog record);
}
