package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.authentication.application.model.MfaTrustedDeviceDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.MfaTrustedDeviceSaveDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.MfaTrustedDeviceUpdateDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.MfaTrustedDeviceVO;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.MfaTrustedDevice;

/**
 * <p>
 * MFA可信设备凭证 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
public interface MfaTrustedDeviceService {


    /**
     * MFA可信设备凭证分页条件查询
     *
     * @param page                 分页入参
     * @param mfaTrustedDeviceDto MFA可信设备凭证DTO分页查询对象
     * @return Page<MfaTrustedDeviceVO>
     */
    Page<MfaTrustedDeviceVO> page(Page<MfaTrustedDevice> page, MfaTrustedDeviceDTO mfaTrustedDeviceDto);


    /**
     * MFA可信设备凭证集合条件查询
     *
     * @param mfaTrustedDeviceDto MFA可信设备凭证DTO查询对象
     * @return List<MfaTrustedDeviceVO>
     */
    List<MfaTrustedDeviceVO> list(MfaTrustedDeviceDTO mfaTrustedDeviceDto);


    /**
     * 根据id查询MFA可信设备凭证
     *
     * @param id id
     * @return MfaTrustedDeviceVO
     */
    MfaTrustedDeviceVO getById(Long id);

    /**
     * 新增MFA可信设备凭证
     *
     * @param mfaTrustedDeviceSaveDto MFA可信设备凭证新增DTO
     * @return boolean
     */
    boolean save(MfaTrustedDeviceSaveDTO mfaTrustedDeviceSaveDto);


    /**
     * 修改MFA可信设备凭证
     *
     * @param mfaTrustedDeviceUpdateDto MFA可信设备凭证修改DTO
     * @return boolean
     */
    boolean updateById(MfaTrustedDeviceUpdateDTO mfaTrustedDeviceUpdateDto);


    /**
     * 根据id删除MFA可信设备凭证
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

    /**
     * 撤销可信设备凭证（置 revoked_at），区别于物理删除。
     *
     * @param id 主键ID
     * @return 是否撤销成功
     */
    boolean revoke(Long id);

    /**
     * MFA 完成时签发或刷新可信设备凭证（upsert）：同一四元组已存在则清空 revoked_at、刷新 expires_at，
     * 否则新增。remember_ttl 为空或 ≤0 时不签发。
     *
     * @param tenantId           租户ID
     * @param userId             用户ID
     * @param appId              应用ID
     * @param deviceHash         设备凭证哈希
     * @param acr                本次 MFA 满足的 ACR
     * @param rememberTtlSeconds 记住时长（秒）
     * @param userAgent          UA 快照（可空）
     * @param clientIp           IP 快照（可空）
     * @return 是否签发
     */
    boolean issueDevice(String tenantId, Long userId, String appId, String deviceHash,
                        String acr, Integer rememberTtlSeconds, String userAgent, String clientIp);
}
