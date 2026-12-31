package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantPasskeyRpConfigQueryDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantPasskeyRpConfigSaveCommand;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantPasskeyRpConfigVO;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantPasskeyConfigRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantPasskeyConfig;
import com.github.sparkzxl.oauth.administration.shared.application.port.RequestContextScope;
import com.github.sparkzxl.oauth.administration.authentication.domain.model.TenantPasskeyWebAuthnPolicy;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.PasskeyCredentialRepository;
import com.github.sparkzxl.oauth.administration.platform.application.service.TenantInteractionFrontendApplicationService;
import com.github.sparkzxl.oauth.administration.platform.application.model.InteractionFrontendVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 租户PasskeyRP配置应用服务
 * </p>
 * <p>
 * 平台管理员维护、租户只读；数据库是唯一来源。保存只做 WebAuthn 协议校验：
 * {@code rp_id} 与 {@code origins} 必须形状合法且从属一致，业务允许范围完全以本行值为准。租户存在
 * ACTIVE 凭据时禁止修改 {@code rp_id}，避免既有凭据静默失效。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
@Slf4j
@Service
public class TenantPasskeyRpConfigApplicationService {

    private static final String ORIGIN_SEPARATOR = ",";

    private final TenantPasskeyConfigRepository repository;
    private final TenantInfoRepository tenantInfoRepository;
    private final PasskeyCredentialRepository passkeyCredentialRepository;
    private final RequestContextScope requestContextScope;
    private final TenantInteractionFrontendApplicationService interactionFrontendApplicationService;

    /**
     * 创建租户PasskeyRP配置应用服务
     *
     * @param repository                  租户PasskeyRP配置仓储
     * @param tenantInfoRepository        租户仓储
     * @param passkeyCredentialRepository Passkey 凭据仓储
     * @param requestContextScope         请求上下文作用域端口（默认配置写入需要切到新租户）
     */
    public TenantPasskeyRpConfigApplicationService(TenantPasskeyConfigRepository repository,
                                                   TenantInfoRepository tenantInfoRepository,
                                                   PasskeyCredentialRepository passkeyCredentialRepository,
                                                   RequestContextScope requestContextScope,
                                                   TenantInteractionFrontendApplicationService interactionFrontendApplicationService) {
        this.repository = repository;
        this.tenantInfoRepository = tenantInfoRepository;
        this.passkeyCredentialRepository = passkeyCredentialRepository;
        this.requestContextScope = requestContextScope;
        this.interactionFrontendApplicationService = interactionFrontendApplicationService;
    }

    /**
     * 分页查询租户PasskeyRP配置
     *
     * @param page  分页对象，含页码与每页条数
     * @param query 查询条件
     * @return 配置视图分页
     */
    public Page<TenantPasskeyRpConfigVO> page(Page<TenantInfo> page, TenantPasskeyRpConfigQueryDTO query) {
        LambdaQueryWrapper<TenantInfo> wrapper = new LambdaQueryWrapper<>();
        if (query != null) {
            wrapper.like(StringUtils.isNotBlank(query.getTenantId()), TenantInfo::getTenantId, query.getTenantId());
            wrapper.like(StringUtils.isNotBlank(query.getTenantName()), TenantInfo::getName, query.getTenantName());
        }
        wrapper.orderByAsc(TenantInfo::getTenantId);
        Page<TenantInfo> tenantPage = tenantInfoRepository.page(page, wrapper);

        Page<TenantPasskeyRpConfigVO> result = new Page<>(tenantPage.getCurrent(), tenantPage.getSize(),
                tenantPage.getTotal());
        result.setRecords(tenantPage.getRecords().stream()
                .map(tenant -> view(tenant.getTenantId(), tenant.getName(), rpIdLocked(tenant.getTenantId())))
                .collect(Collectors.toList()));
        return result;
    }

    /**
     * 查询单个租户的 Passkey RP 配置
     *
     * @param tenantId 租户 ID
     * @return 配置视图
     * @throws IllegalArgumentException 租户不存在时抛出
     */
    public TenantPasskeyRpConfigVO detail(String tenantId) {
        TenantInfo tenant = requireTenant(tenantId);
        return view(tenant.getTenantId(), tenant.getName(), rpIdLocked(tenant.getTenantId()));
    }

    /**
     * 保存租户PasskeyRP配置
     *
     * @param command 保存命令
     * @return 保存成功时返回 {@code true}
     * @throws IllegalArgumentException 字段非法、取值越界或触碰 rp_id 保护时抛出
     * @throws IllegalStateException    版本冲突时抛出
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean save(TenantPasskeyRpConfigSaveCommand command) {
        if (command == null) {
            throw new IllegalArgumentException("Passkey RP 配置不能为空");
        }
        TenantInfo tenant = requireTenant(command.getTenantId());
        String tenantId = tenant.getTenantId();
        if (command.getEnabled() == null) {
            throw new IllegalArgumentException("启用状态不能为空");
        }
        String rpId = StringUtils.trimToNull(command.getRpId());
        if (rpId == null) {
            throw new IllegalArgumentException("RP ID 不能为空");
        }
        rpId = TenantPasskeyWebAuthnPolicy.normalizeRpId(rpId);
        String invalid = TenantPasskeyWebAuthnPolicy
                .invalidReason(rpId, command.getOrigins()).orElse(null);
        if (invalid != null) {
            throw new IllegalArgumentException("Passkey RP 配置不符合 WebAuthn 规则：" + invalid);
        }
        List<String> origins = TenantPasskeyWebAuthnPolicy.normalizeOrigins(command.getOrigins());

        TenantPasskeyConfig existing = repository.findByTenantId(tenantId).orElse(null);
        if (existing == null) {
            if (command.getVersion() != null && command.getVersion() != 0) {
                throw new IllegalStateException("Passkey RP 配置已被其他管理员修改，请刷新后重试");
            }
        } else if (!Objects.equals(command.getVersion(), existing.getVersion())) {
            throw new IllegalStateException("Passkey RP 配置已被其他管理员修改，请刷新后重试");
        }
        if (existing != null && !rpId.equals(existing.getRpId())
                && rpIdLocked(tenantId)) {
            throw new IllegalArgumentException(
                    "该租户已有生效的 Passkey 凭据，修改 RP ID 会使既有凭据失效；请先撤销全部凭据");
        }

        TenantPasskeyConfig config = new TenantPasskeyConfig()
                .setTenantId(tenantId)
                .setEnabled(Boolean.TRUE.equals(command.getEnabled()))
                .setRpId(rpId)
                .setOrigins(String.join(ORIGIN_SEPARATOR, origins));
        if (existing == null) {
            return withTenantContext(tenantId, () -> repository.save(config.setVersion(0)));
        }
        return withTenantContext(tenantId,
                () -> repository.updateById(config.setId(existing.getId()).setVersion(existing.getVersion())));
    }

    /**
     * 为新建租户播种部署常量，默认关闭。
     *
     * @param tenantId 租户 ID
     * @return 已存在或播种成功时返回 {@code true}
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean provisionDefault(String tenantId) {
        if (StringUtils.isBlank(tenantId) || repository.findByTenantId(tenantId.trim()).isPresent()) {
            return true;
        }
        TenantPasskeyConfig config = new TenantPasskeyConfig()
                .setTenantId(tenantId.trim())
                .setEnabled(false)
                .setRpId("")
                .setOrigins("")
                .setVersion(0);
        return withTenantContext(tenantId.trim(), () -> repository.save(config));
    }

    /**
     * 租户登录策略只读展示所需的原始配置值
     *
     * @param tenantId 租户 ID
     * @return 原始配置行；不存在时为空
     */
    public java.util.Optional<TenantPasskeyConfig> rawConfig(String tenantId) {
        return StringUtils.isBlank(tenantId)
                ? java.util.Optional.empty() : repository.findByTenantId(tenantId.trim());
    }

    private TenantPasskeyRpConfigVO view(String tenantId, String tenantName, boolean rpIdLocked) {
        TenantPasskeyConfig config = repository.findByTenantId(tenantId).orElse(null);
        return new TenantPasskeyRpConfigVO()
                .setTenantId(tenantId)
                .setTenantName(tenantName)
                .setEnabled(config != null && Boolean.TRUE.equals(config.getEnabled()))
                .setRpId(config == null ? null : config.getRpId())
                .setOrigins(config == null ? Collections.emptyList() : splitOrigins(config.getOrigins()))
                .setVersion(config == null ? null : config.getVersion())
                .setRpIdLocked(rpIdLocked)
                .setAllowedRpIds(allowedRpIds(config))
                .setAllowedOrigins(allowedOrigins(config));
    }

    /**
     * origin 候选派生：已保存值优先（去重），再从部署可信域（交互页前端登记表 origin）派生去重候选。
     *
     * <p>新租户配置行 origins 为空，若只回显已保存值将无可选项、无法在界面启用；
     * 与 {@link #allowedRpIds} 同口径从登记表派生，界面仍只允许从候选选择、不允许自由输入。
     * 登记表读取失败仅告警并回落已保存值，不阻断配置页，也不抛 500。</p>
     *
     * @param config 当前配置行；可为空
     * @return 去重后的 origin 候选列表
     */
    private List<String> allowedOrigins(TenantPasskeyConfig config) {
        List<String> candidates = new ArrayList<>();
        if (config != null) {
            for (String origin : splitOrigins(config.getOrigins())) {
                if (!candidates.contains(origin)) {
                    candidates.add(origin);
                }
            }
        }
        try {
            for (InteractionFrontendVO frontend : interactionFrontendApplicationService.registry()) {
                String origin = frontend.getOrigin() == null ? null : frontend.getOrigin().toString();
                if (StringUtils.isBlank(origin) || candidates.contains(origin)) {
                    continue;
                }
                candidates.add(origin);
            }
        } catch (Exception e) {
            log.warn("origin 候选从交互页前端登记表派生失败，回落仅返回已保存值", e);
        }
        return Collections.unmodifiableList(candidates);
    }

    /**
     * rp_id 候选派生：已保存值优先，其余从部署下发的交互页前端登记表 origin 域名推导。
     *
     * <p>登记表 origin 即部署可信域（默认前端 origin 必须等于部署 browser origin），
     * 候选 host 需通过 {@link TenantPasskeyWebAuthnPolicy} 的 rp_id/origin 组合校验；
     * 登记表读取失败或为空时回落仅返回已保存值，不阻断配置页。</p>
     *
     * @param config 当前配置行；可为空
     * @return 去重后的 rp_id 候选列表
     */
    private List<String> allowedRpIds(TenantPasskeyConfig config) {
        List<String> candidates = new ArrayList<>();
        if (config != null && StringUtils.isNotBlank(config.getRpId())) {
            candidates.add(TenantPasskeyWebAuthnPolicy.normalizeRpId(config.getRpId()));
        }
        try {
            for (InteractionFrontendVO frontend : interactionFrontendApplicationService.registry()) {
                String host = frontend.getOrigin() == null ? null : frontend.getOrigin().getHost();
                if (host == null) {
                    continue;
                }
                String rpId = TenantPasskeyWebAuthnPolicy.normalizeRpId(host);
                if (candidates.contains(rpId)) {
                    continue;
                }
                boolean valid = !TenantPasskeyWebAuthnPolicy
                        .invalidReason(rpId, Collections.singletonList("https://" + rpId)).isPresent();
                if (valid) {
                    candidates.add(rpId);
                }
            }
        } catch (Exception e) {
            log.warn("rp_id 候选从交互页前端登记表派生失败，回落仅返回已保存值", e);
        }
        return Collections.unmodifiableList(candidates);
    }

    private static List<String> splitOrigins(String csv) {
        if (StringUtils.isBlank(csv)) {
            return Collections.emptyList();
        }
        return Arrays.stream(csv.split(ORIGIN_SEPARATOR))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .collect(Collectors.toList());
    }

    private TenantInfo requireTenant(String tenantId) {
        if (StringUtils.isBlank(tenantId)) {
            throw new IllegalArgumentException("租户不能为空");
        }
        TenantInfo tenant = tenantInfoRepository.getByTenantId(tenantId.trim());
        if (tenant == null) {
            throw new IllegalArgumentException("租户不存在");
        }
        return tenant;
    }

    /**
     * 判断租户的 rp_id 是否已被生效凭据锁定。
     *
     * <p>凭据表受隐式租户拦截，必须在目标租户上下文中查询。</p>
     *
     * @param tenantId 租户 ID
     * @return 存在生效凭据时返回 {@code true}
     */
    private boolean rpIdLocked(String tenantId) {
        return withTenantContext(tenantId, () -> passkeyCredentialRepository.existsActiveByTenant(tenantId));
    }

    /**
     * 在目标租户上下文中执行写入。
     *
     * <p>平台管理员可能维护其他租户的 RP 配置，而 MyBatis-Plus 的隐式租户条件会按当前上下文过滤，
     * 因此写入前显式切换租户上下文，保留租户拦截器的双保险语义。</p>
     *
     * @param tenantId 目标租户
     * @param action   写入动作
     * @param <T>      返回类型
     * @return 动作结果
     */
    private <T> T withTenantContext(String tenantId, Supplier<T> action) {
        return requestContextScope.runAsTenant(tenantId, action);
    }
}
