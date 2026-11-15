package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.time.LocalDateTime;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.EnterpriseCaRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.EnterpriseCa;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.AuthenticatedIdentitySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.CaIdentityFacade;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.CaIdentityNotFoundException;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.IdentitySnapshotNotFoundException;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.UserIdentityQuery;
import org.springframework.stereotype.Component;

/**
 * 管理CA身份Facade。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
public class AdministrationCaIdentityFacade implements CaIdentityFacade {

    private final EnterpriseCaRepository enterpriseCaRepository;
    private final UserIdentityQuery userIdentityQuery;

    /**
     * AdministrationCaIdentityFacade构造器。
     *
     * @param enterpriseCaRepository 企业CARepository参数
     * @param userIdentityQuery      用户身份查询条件
     */
    public AdministrationCaIdentityFacade(EnterpriseCaRepository enterpriseCaRepository,
                                          UserIdentityQuery userIdentityQuery) {
        this.enterpriseCaRepository = enterpriseCaRepository;
        this.userIdentityQuery = userIdentityQuery;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public AuthenticatedIdentitySnapshot resolve(String tenantId, String certificateSubject,
                                                 String certificateSerialNumber,
                                                 LocalDateTime effectiveTime,
                                                 LocalDateTime expirationTime) {
        if (StringUtils.isAnyBlank(tenantId, certificateSubject, certificateSerialNumber)) {
            throw new CaIdentityNotFoundException(CaIdentityNotFoundException.Reason.CERTIFICATE_NOT_TRUSTED);
        }
        EnterpriseCa certificate = enterpriseCaRepository.getOne(new LambdaQueryWrapper<EnterpriseCa>()
                .eq(EnterpriseCa::getCaUkeySn, certificateSerialNumber)
                .eq(EnterpriseCa::getSocialCreditCode, certificateSubject)
                .orderByAsc(EnterpriseCa::getId)
                .last("limit 1"));
        if (certificate == null || StringUtils.isBlank(certificate.getBindUserAccount())) {
            throw new CaIdentityNotFoundException(certificate == null
                    ? CaIdentityNotFoundException.Reason.CERTIFICATE_NOT_FOUND
                    : CaIdentityNotFoundException.Reason.CERTIFICATE_NOT_BOUND);
        }
        EnterpriseCa update = new EnterpriseCa();
        update.setId(certificate.getId());
        update.setEffectiveTime(effectiveTime);
        update.setExpirationTime(expirationTime);
        enterpriseCaRepository.updateById(update);
        try {
            return userIdentityQuery.findByUsername(tenantId, certificate.getBindUserAccount());
        } catch (IdentitySnapshotNotFoundException exception) {
            if (exception.reason() == IdentitySnapshotNotFoundException.Reason.TENANT_MISMATCH) {
                throw new CaIdentityNotFoundException(CaIdentityNotFoundException.Reason.TENANT_MISMATCH);
            }
            throw new CaIdentityNotFoundException(CaIdentityNotFoundException.Reason.BOUND_USER_NOT_FOUND);
        }
    }
}
