package com.github.sparkzxl.oauth.administration.platform.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.entity.OptRecordLog;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.administration.platform.application.model.OperateLogDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OperateLogVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OperateLog;

/**
 * Operate日志转换。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
public final class OperateLogConvert {

    private OperateLogConvert() {
    }

    /**
     * 从。
     *
     * @param source 来源参数
     * @return 处理结果
     */
    public static OperateLog from(OptRecordLog source) {
        return new OperateLog()
                .setTenantId(source.getTenantId())
                .setIp(source.getIp())
                .setRequestUrl(source.getRequestUrl())
                .setBizNo(source.getBizNo())
                .setCategory(source.getCategory())
                .setDetail(source.getDetail() == null ? source.getCategory() : source.getDetail())
                .setOperatorId(source.getOperatorId())
                .setOperator(source.getOperator())
                .setStartTime(source.getStartTime())
                .setFinishTime(source.getFinishTime())
                .setConsumeTime(source.getConsumeTime())
                .setErrorMsg(source.getErrorMsg())
                .setTraceId(source.getTraceId())
                .setCreatedAt(LocalDateTime.now());
    }

    /**
     * 查询。
     *
     * @param source 来源参数
     * @return 处理结果
     */
    public static OperateLog query(OperateLogDTO source) {
        return new OperateLog()
                .setBizNo(source.getBizNo())
                .setCategory(source.getCategory())
                .setOperatorId(source.getOperatorId())
                .setOperator(source.getOperator())
                .setRequestUrl(source.getRequestUrl())
                .setStartTime(source.getStartTime())
                .setFinishTime(source.getFinishTime());
    }

    /**
     * 转换为VO。
     *
     * @param source 来源参数
     * @return 结果对象
     */
    public static OperateLogVO toVO(OperateLog source) {
        if (source == null) {
            return null;
        }
        return new OperateLogVO()
                .setId(source.getId())
                .setTenantId(source.getTenantId())
                .setIp(source.getIp())
                .setRequestUrl(source.getRequestUrl())
                .setBizNo(source.getBizNo())
                .setCategory(source.getCategory())
                .setDetail(source.getDetail())
                .setOperatorId(source.getOperatorId())
                .setOperator(source.getOperator())
                .setStartTime(source.getStartTime())
                .setFinishTime(source.getFinishTime())
                .setConsumeTime(source.getConsumeTime())
                .setErrorMsg(source.getErrorMsg())
                .setTraceId(source.getTraceId())
                .setCreatedAt(source.getCreatedAt());
    }

    /**
     * 转换为VO列表。
     *
     * @param source 来源参数
     * @return 结果列表，无匹配记录时为空
     */
    public static List<OperateLogVO> toVOList(List<OperateLog> source) {
        if (source == null || source.isEmpty()) {
            return Collections.emptyList();
        }
        return source.stream().map(OperateLogConvert::toVO).collect(Collectors.toList());
    }

    /**
     * 转换为VO分页。
     *
     * @param source 来源参数
     * @return 分页结果
     */
    public static Page<OperateLogVO> toVOPage(Page<OperateLog> source) {
        Page<OperateLogVO> target = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        target.setRecords(toVOList(source.getRecords()));
        return target;
    }
}
