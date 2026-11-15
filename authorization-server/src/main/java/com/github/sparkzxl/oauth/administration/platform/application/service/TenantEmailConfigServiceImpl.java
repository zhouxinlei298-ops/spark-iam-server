package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantEmailConfigDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantEmailConfigSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantEmailConfigUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantEmailConfigVO;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.TenantEmailConfigRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.TenantEmailConfig;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 租户邮箱配置服务实现。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
@Slf4j
@RequiredArgsConstructor
@org.springframework.stereotype.Service
public class TenantEmailConfigServiceImpl implements TenantEmailConfigService {

    private static final int MIN_SMTP_PORT = 1;
    private static final int MAX_SMTP_PORT = 65535;

    private final TenantEmailConfigRepository tenantEmailConfigRepository;
    private final TenantEmailPasswordEncryptionService passwordEncryptionService;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * {@inheritDoc}
     */
    @Override
    public Page<TenantEmailConfigVO> page(Page<TenantEmailConfig> page, TenantEmailConfigDTO ignored) {
        String tenantId = currentTenantId();
        Page<TenantEmailConfig> result = tenantEmailConfigRepository.page(page,
                new LambdaQueryWrapper<TenantEmailConfig>().eq(TenantEmailConfig::getTenantId, tenantId));
        Page<TenantEmailConfigVO> viewPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        viewPage.setRecords(result.getRecords().stream().map(this::toView).collect(Collectors.toList()));
        return viewPage;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<TenantEmailConfigVO> list(TenantEmailConfigDTO ignored) {
        String tenantId = currentTenantId();
        return tenantEmailConfigRepository.list(new LambdaQueryWrapper<TenantEmailConfig>().last(QueryLimiter.listLimitSql())
                        .eq(TenantEmailConfig::getTenantId, tenantId))
                .stream().map(this::toView).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TenantEmailConfigVO getById(Long id) {
        return toView(requireOwnedConfig(id));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(TenantEmailConfigSaveDTO request) {
        ArgumentAssert.notNull(request, "租户邮件配置不能为空");
        String tenantId = currentTenantId();
        ArgumentAssert.isTrue(tenantEmailConfigRepository.getOne(new LambdaQueryWrapper<TenantEmailConfig>()
                        .eq(TenantEmailConfig::getTenantId, tenantId)) == null,
                "当前租户已存在SMTP配置，请使用更新接口");

        TenantEmailConfig config = new TenantEmailConfig()
                .setTenantId(tenantId)
                .setSmtpHost(trim(request.getSmtpHost()))
                .setSmtpPort(request.getSmtpPort())
                .setUsername(trim(request.getUsername()))
                .setEncryption(normalizeEncryption(request.getEncryption()))
                .setFromAddress(trim(request.getFromAddress()))
                .setEnabled(Boolean.TRUE.equals(request.getEnabled()));
        validate(config, request.getPassword());
        applyEncryptedPassword(config, request.getPassword());
        return tenantEmailConfigRepository.save(config);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(TenantEmailConfigUpdateDTO request) {
        ArgumentAssert.notNull(request, "租户邮件配置不能为空");
        TenantEmailConfig config = requireOwnedConfig(request.getId());
        applyUpdate(config, request);
        validate(config, null);
        if (StringUtils.isNotBlank(request.getPassword())) {
            applyEncryptedPassword(config, request.getPassword());
        }
        return tenantEmailConfigRepository.updateById(config);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        TenantEmailConfig config = requireOwnedConfig(id);
        return tenantEmailConfigRepository.removeById(config.getId());
    }

    private TenantEmailConfig requireOwnedConfig(Long id) {
        ArgumentAssert.notNull(id, "ID不能为空");
        TenantEmailConfig config = tenantEmailConfigRepository.getById(id);
        ArgumentAssert.notNull(config, "租户邮件配置不存在");
        ArgumentAssert.isTrue(currentTenantId().equals(config.getTenantId()), "无权访问其他租户的邮件配置");
        return config;
    }

    private void applyUpdate(TenantEmailConfig config, TenantEmailConfigUpdateDTO request) {
        if (request.getSmtpHost() != null) {
            config.setSmtpHost(trim(request.getSmtpHost()));
        }
        if (request.getSmtpPort() != null) {
            config.setSmtpPort(request.getSmtpPort());
        }
        if (request.getUsername() != null) {
            config.setUsername(trim(request.getUsername()));
        }
        if (request.getEncryption() != null) {
            config.setEncryption(normalizeEncryption(request.getEncryption()));
        }
        if (request.getFromAddress() != null) {
            config.setFromAddress(trim(request.getFromAddress()));
        }
        if (request.getEnabled() != null) {
            config.setEnabled(request.getEnabled());
        }
    }

    private void validate(TenantEmailConfig config, String passwordForCreate) {
        ArgumentAssert.notBlank(config.getSmtpHost(), "SMTP地址不能为空");
        ArgumentAssert.isTrue(config.getSmtpHost().length() <= 255 && !containsWhitespace(config.getSmtpHost()),
                "SMTP地址格式不正确");
        ArgumentAssert.notNull(config.getSmtpPort(), "SMTP端口不能为空");
        ArgumentAssert.isTrue(config.getSmtpPort() >= MIN_SMTP_PORT && config.getSmtpPort() <= MAX_SMTP_PORT,
                "SMTP端口必须在1到65535之间");
        ArgumentAssert.notBlank(config.getUsername(), "SMTP账号不能为空");
        ArgumentAssert.isTrue(config.getUsername().length() <= 255, "SMTP账号长度不能超过255");
        ArgumentAssert.notBlank(config.getEncryption(), "SMTP传输加密方式不能为空");
        ArgumentAssert.isTrue("NONE".equals(config.getEncryption()) || "SSL".equals(config.getEncryption())
                || "TLS".equals(config.getEncryption()), "SMTP传输加密方式仅支持NONE、SSL或TLS");
        ArgumentAssert.notBlank(config.getFromAddress(), "发件人地址不能为空");
        ArgumentAssert.isTrue(config.getFromAddress().length() <= 255 && isValidEmail(config.getFromAddress()),
                "发件人地址格式不正确");
        if (passwordForCreate != null) {
            ArgumentAssert.notBlank(passwordForCreate, "SMTP密码不能为空");
        } else {
            ArgumentAssert.notBlank(config.getPasswordEncrypted(), "SMTP密码未配置");
            ArgumentAssert.notBlank(config.getPasswordKeyVersion(), "SMTP密码密钥版本未配置");
        }
    }

    private void applyEncryptedPassword(TenantEmailConfig config, String password) {
        TenantEmailPasswordEncryptionService.EncryptedPassword encrypted = passwordEncryptionService.encrypt(password);
        config.setPasswordEncrypted(encrypted.getCiphertext()).setPasswordKeyVersion(encrypted.getKeyVersion());
    }

    private String currentTenantId() {
        String tenantId = currentTenantProvider.currentTenantId();
        ArgumentAssert.notBlank(tenantId, "租户上下文不能为空");
        return tenantId;
    }

    private TenantEmailConfigVO toView(TenantEmailConfig config) {
        ArgumentAssert.notNull(config, "租户邮件配置不存在");
        return new TenantEmailConfigVO()
                .setId(config.getId())
                .setTenantId(config.getTenantId())
                .setSmtpHost(config.getSmtpHost())
                .setSmtpPort(config.getSmtpPort())
                .setUsername(config.getUsername())
                .setEncryption(config.getEncryption())
                .setFromAddress(config.getFromAddress())
                .setEnabled(config.getEnabled())
                .setCreatedAt(config.getCreatedAt())
                .setUpdatedAt(config.getUpdatedAt());
    }

    private String normalizeEncryption(String encryption) {
        return StringUtils.isBlank(encryption) ? null : encryption.trim().toUpperCase(Locale.ROOT);
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }

    private boolean containsWhitespace(String value) {
        for (int index = 0; index < value.length(); index++) {
            if (Character.isWhitespace(value.charAt(index))) {
                return true;
            }
        }
        return false;
    }

    private boolean isValidEmail(String value) {
        int at = value.lastIndexOf('@');
        return at > 0 && at < value.length() - 1 && value.indexOf(' ') < 0 && value.indexOf('\n') < 0
                && value.indexOf('\r') < 0;
    }
}
