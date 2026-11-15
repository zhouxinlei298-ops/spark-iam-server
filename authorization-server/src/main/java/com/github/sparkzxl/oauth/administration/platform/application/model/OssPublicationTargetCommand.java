package com.github.sparkzxl.oauth.administration.platform.application.model;

import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/**
 * 平台管理目标及完整范围的变更命令，不含凭据。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Getter
@Setter
public class OssPublicationTargetCommand {

    private Long id;

    private long version;

    private String name;

    private String namespaceId;

    private String groupName;

    private String dataId;

    private String serviceCode;

    private String tenantScope;

    private List<String> tenantIds = new ArrayList<>();

    private List<Long> configIds = new ArrayList<>();

    private boolean enabled;
}
