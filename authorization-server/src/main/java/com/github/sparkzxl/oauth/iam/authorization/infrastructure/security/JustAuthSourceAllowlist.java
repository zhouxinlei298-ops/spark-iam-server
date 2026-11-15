package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.social.justauth.JustAuthSchemaCatalog;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import me.zhyd.oauth.config.AuthDefaultSource;
import me.zhyd.oauth.config.AuthSource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Just认证来源允许清单。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class JustAuthSourceAllowlist {

    private final Set<String> allowedSources;

    /**
     * JustAuthSourceAllowlist构造器。
     *
     * @param customSources custom来源参数
     */
    public JustAuthSourceAllowlist(List<AuthSource> customSources) {
        Set<String> names = new LinkedHashSet<>();
        for (AuthDefaultSource source : AuthDefaultSource.values()) {
            names.add(source.getName());
        }
        if (customSources != null) {
            for (AuthSource source : customSources) {
                try {
                    if (source != null && source.getName() != null) {
                        names.add(source.getName());
                    }
                } catch (RuntimeException exception) {
                    log.debug("Skipping unreadable custom AuthSource bean", exception);
                }
            }
        }
        this.allowedSources = Collections.unmodifiableSet(names);
    }

    /**
     * 判断允许。
     *
     * @param adapterSource 适配器来源参数
     * @return 是否成功
     */
    public boolean isAllowed(String adapterSource) {
        return adapterSource != null && allowedSources.contains(adapterSource);
    }

    /**
     * 允许来源。
     *
     * @return 结果列表，无匹配记录时为空
     */
    public Set<String> allowedSources() {
        return allowedSources;
    }

    /**
     * display名称Of。
     *
     * @param source 来源参数
     * @return 字符串结果
     */
    public String displayNameOf(String source) {
        return String.format("%s（%s）", JustAuthSchemaCatalog.displayNameOf(source), source);
    }
}
