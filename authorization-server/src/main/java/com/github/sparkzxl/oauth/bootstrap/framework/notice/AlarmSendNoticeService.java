package com.github.sparkzxl.oauth.bootstrap.framework.notice;

import com.github.sparkzxl.alarm.entity.AlarmRequest;
import com.github.sparkzxl.alarm.enums.MessageSubType;
import com.github.sparkzxl.alarm.send.AlarmClient;
import com.github.sparkzxl.mybatis.send.AbstractSendNoticeService;
import com.github.sparkzxl.mybatis.send.SqlMonitorMessage;
import com.google.common.collect.Maps;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * sql告警通知
 *
 * @author zhouxinlei
 * @since 2022-06-16 17:43:34
 */
@Component
public class AlarmSendNoticeService extends AbstractSendNoticeService {

    private final AlarmClient alarmClient;

    @Value("${spring.application.name}")
    private String applicationName;

    @Value("${spring.profiles.active}")
    private String environment;

    /**
     * AlarmSendNoticeService构造器。
     *
     * @param alarmClient alarm客户端参数
     */
    public AlarmSendNoticeService(@Autowired(required = false) AlarmClient alarmClient) {
        this.alarmClient = alarmClient;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void sendNotice(SqlMonitorMessage sqlMonitorMessage) {
        AlarmRequest request = new AlarmRequest();
        request.setTitle("SQL告警通知");
        String messageTemplate = "> - 应用：<font color=\"#1890ff\">#{[applicationName]}</font>\n" +
                "> - 环境：<font color=\"#81C784\">#{[environment]}</font>\n" +
                "> - 地区：<font color=\"#1890ff\">#{[areaName]}</font>\n------\n" +
                "- SQL类型：<font color=\"#ff4837\">#{[type]}</font>\n" +
                "- 检测耗时：**#{[checkTime]}ms**\n" +
                "- 执行耗时：**#{[executeTime]}ms**\n" +
                "- SQLId：**#{[sqlId]}**\n" +
                "- SQL语句：**#{[sql]}**\n" +
                "- 方法调用信息：\n```\n#{[stackTrace]}\n```\n------\n" +
                "- 异常信息：\n```\n#{[exceptionMsg]}\n```\n";
        request.setContent(messageTemplate);
        Map<String, Object> variables = Maps.newHashMap();
        variables.put("applicationName", applicationName);
        variables.put("environment", environment);
        variables.put("type", sqlMonitorMessage.getType().name());
        variables.put("sqlId", sqlMonitorMessage.getSqlId());
        variables.put("sql", sqlMonitorMessage.getSql());
        variables.put("exceptionMsg", sqlMonitorMessage.getExceptionMsg());
        variables.put("stackTrace", sqlMonitorMessage.getStackTrace());
        variables.put("checkTime", sqlMonitorMessage.getCheckTime());
        variables.put("executeTime", sqlMonitorMessage.getExecuteTime());
        request.setVariables(variables);
        alarmClient.designatedRobotSend("sql", MessageSubType.MARKDOWN, request);
    }
}
