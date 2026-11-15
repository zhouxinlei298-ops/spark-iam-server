package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import com.github.sparkzxl.oauth.administration.authentication.application.convert.MfaTrustedDeviceConvert;
import com.github.sparkzxl.oauth.administration.authentication.application.model.MfaTrustedDeviceDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.MfaTrustedDeviceSaveDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.MfaTrustedDeviceUpdateDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.MfaTrustedDeviceVO;
import com.github.sparkzxl.oauth.administration.authentication.application.service.MfaTrustedDeviceService;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.MfaTrustedDeviceRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.MfaTrustedDevice;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * MFA可信设备凭证 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MfaTrustedDeviceServiceImpl implements MfaTrustedDeviceService {

    private final MfaTrustedDeviceRepository mfaTrustedDeviceRepository;

    /**
     * 分页条件查询
     *
     * @param mfaTrustedDeviceDto MFA可信设备凭证DTO对象
     * @param page 分页入参
     * @return Page<MfaTrustedDeviceVO>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    @Override
    public Page<MfaTrustedDeviceVO> page(Page<MfaTrustedDevice> page, MfaTrustedDeviceDTO mfaTrustedDeviceDto) {
        queryPageCheck(mfaTrustedDeviceDto);
        MfaTrustedDevice mfaTrustedDevice = convertPageQueryMfaTrustedDevice(mfaTrustedDeviceDto);
        QueryWrapper<MfaTrustedDevice> queryWrapper = new QueryWrapper<>(mfaTrustedDevice);
        buildPageQueryWrapper(mfaTrustedDevice, queryWrapper);
        Page<MfaTrustedDevice> mfaTrustedDevicePage = mfaTrustedDeviceRepository.page(page, queryWrapper);
        return assignment(convertMfaTrustedDeviceVoPage(mfaTrustedDevicePage));
    }

    /**
     * 分页条件检查
     *
     * @param mfaTrustedDeviceDto MFA可信设备凭证DTO对象
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void queryPageCheck(MfaTrustedDeviceDTO mfaTrustedDeviceDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param mfaTrustedDeviceDto MFA可信设备凭证DTO对象
     * @return MfaTrustedDevice
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private MfaTrustedDevice convertPageQueryMfaTrustedDevice(MfaTrustedDeviceDTO mfaTrustedDeviceDto) {
        return MfaTrustedDeviceConvert.INSTANCE.convertMfaTrustedDevice(mfaTrustedDeviceDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param mfaTrustedDevice MFA可信设备凭证
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void buildPageQueryWrapper(MfaTrustedDevice mfaTrustedDevice, QueryWrapper<MfaTrustedDevice> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param mfaTrustedDeviceVoPage 分页显示VO
     * @return Page<MfaTrustedDevice>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private Page<MfaTrustedDeviceVO> assignment(Page<MfaTrustedDeviceVO> mfaTrustedDeviceVoPage) {
        mfaTrustedDeviceVoPage.getRecords().forEach(mfaTrustedDeviceVo -> {
        });
        return mfaTrustedDeviceVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<MfaTrustedDevice>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private Page<MfaTrustedDeviceVO> convertMfaTrustedDeviceVoPage(Page<MfaTrustedDevice> page) {
        return MfaTrustedDeviceConvert.INSTANCE.convertMfaTrustedDeviceVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param mfaTrustedDeviceDto MFA可信设备凭证DTO对象
     * @return List<MfaTrustedDeviceVO>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    @Override
    public List<MfaTrustedDeviceVO> list(MfaTrustedDeviceDTO mfaTrustedDeviceDto) {
        queryListCheck(mfaTrustedDeviceDto);
        MfaTrustedDevice mfaTrustedDevice = convertMfaTrustedDeviceListQuery(mfaTrustedDeviceDto);
        QueryWrapper<MfaTrustedDevice> queryWrapper = new QueryWrapper<>(mfaTrustedDevice);
        buildListQueryWrapper(mfaTrustedDevice, queryWrapper);
        List<MfaTrustedDevice> mfaTrustedDeviceList = mfaTrustedDeviceRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<MfaTrustedDeviceVO> mfaTrustedDeviceVoList = convertMfaTrustedDeviceVoList(mfaTrustedDeviceList);
        return assignment(mfaTrustedDeviceVoList);
    }

    /**
     * 集合条件检查
     *
     * @param mfaTrustedDeviceDto MFA可信设备凭证DTO对象
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void queryListCheck(MfaTrustedDeviceDTO mfaTrustedDeviceDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param mfaTrustedDeviceDto MFA可信设备凭证DTO对象
     * @return Page<MfaTrustedDevice>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private MfaTrustedDevice convertMfaTrustedDeviceListQuery(MfaTrustedDeviceDTO mfaTrustedDeviceDto) {
        return MfaTrustedDeviceConvert.INSTANCE.convertMfaTrustedDevice(mfaTrustedDeviceDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param mfaTrustedDevice MFA可信设备凭证
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void buildListQueryWrapper(MfaTrustedDevice mfaTrustedDevice, QueryWrapper<MfaTrustedDevice> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param mfaTrustedDeviceList MFA可信设备凭证列表
     * @return List<MfaTrustedDeviceVO>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    public List<MfaTrustedDeviceVO> convertMfaTrustedDeviceVoList(List<MfaTrustedDevice> mfaTrustedDeviceList) {
        return MfaTrustedDeviceConvert.INSTANCE.convertMfaTrustedDeviceVoList(mfaTrustedDeviceList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param mfaTrustedDeviceVoList MFA可信设备凭证VO列表
     * @return List<MfaTrustedDevice>
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private List<MfaTrustedDeviceVO> assignment(List<MfaTrustedDeviceVO> mfaTrustedDeviceVoList) {
        mfaTrustedDeviceVoList.forEach(mfaTrustedDeviceVo -> {
        });
        return mfaTrustedDeviceVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return MfaTrustedDeviceVO
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    @Override
    public MfaTrustedDeviceVO getById(Long id) {
        MfaTrustedDevice mfaTrustedDevice = mfaTrustedDeviceRepository.getById(id);
        MfaTrustedDeviceVO mfaTrustedDeviceVo = convertMfaTrustedDeviceVo(mfaTrustedDevice);
        return assignment(mfaTrustedDeviceVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param mfaTrustedDevice MFA可信设备凭证
     * @return MfaTrustedDeviceVO
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private MfaTrustedDeviceVO convertMfaTrustedDeviceVo(MfaTrustedDevice mfaTrustedDevice) {
        return MfaTrustedDeviceConvert.INSTANCE.convertMfaTrustedDeviceVo(mfaTrustedDevice);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param mfaTrustedDeviceVo MFA可信设备凭证VO
     * @return MfaTrustedDevice
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private MfaTrustedDeviceVO assignment(MfaTrustedDeviceVO mfaTrustedDeviceVo) {
        return mfaTrustedDeviceVo;
    }

    /**
     * 新增MFA可信设备凭证
     *
     * @param mfaTrustedDeviceSaveDto MFA可信设备凭证新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(MfaTrustedDeviceSaveDTO mfaTrustedDeviceSaveDto) {
        saveCheck(mfaTrustedDeviceSaveDto);
        MfaTrustedDevice mfaTrustedDevice = convertMfaTrustedDeviceSaveModel(mfaTrustedDeviceSaveDto);
        return mfaTrustedDeviceRepository.save(mfaTrustedDevice);
    }

    /**
     * 保存检查
     *
     * @param mfaTrustedDeviceSaveDto MFA可信设备凭证保存Dto
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void saveCheck(MfaTrustedDeviceSaveDTO mfaTrustedDeviceSaveDto) {

    }

    /**
     * 新增模型转换
     *
     * @param mfaTrustedDeviceSaveDto MFA可信设备凭证保存Dto
     * @return MfaTrustedDevice
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private MfaTrustedDevice convertMfaTrustedDeviceSaveModel(MfaTrustedDeviceSaveDTO mfaTrustedDeviceSaveDto) {
        return MfaTrustedDeviceConvert.INSTANCE.convertMfaTrustedDevice(mfaTrustedDeviceSaveDto);
    }

    /**
     * 修改MFA可信设备凭证
     *
     * @param mfaTrustedDeviceUpdateDto MFA可信设备凭证修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(MfaTrustedDeviceUpdateDTO mfaTrustedDeviceUpdateDto) {
        updateCheck(mfaTrustedDeviceUpdateDto);
        MfaTrustedDevice mfaTrustedDevice = convertUpdateMfaTrustedDeviceModel(mfaTrustedDeviceUpdateDto);
        LambdaUpdateWrapper<MfaTrustedDevice> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(mfaTrustedDevice, lambdaUpdateWrapper);
        return mfaTrustedDeviceRepository.update(mfaTrustedDevice, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param mfaTrustedDeviceUpdateDto MFA可信设备凭证更新对象
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void updateCheck(MfaTrustedDeviceUpdateDTO mfaTrustedDeviceUpdateDto) {

    }

    /**
     * 构建修改条件
     *
     * @param mfaTrustedDevice MFA可信设备凭证
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    private void buildUpdateWrapper(MfaTrustedDevice mfaTrustedDevice, LambdaUpdateWrapper<MfaTrustedDevice> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(MfaTrustedDevice::getId, mfaTrustedDevice.getId());
    }

    /**
     * 修改模型转换
     *
     * @param mfaTrustedDeviceUpdateDto MFA可信设备凭证更新对象
     * @return MfaTrustedDevice
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    public MfaTrustedDevice convertUpdateMfaTrustedDeviceModel(MfaTrustedDeviceUpdateDTO mfaTrustedDeviceUpdateDto) {
        ArgumentAssert.notNull(mfaTrustedDeviceUpdateDto.getId(), "ID不能为空");
        return MfaTrustedDeviceConvert.INSTANCE.convertMfaTrustedDevice(mfaTrustedDeviceUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2026-07-26 10:32:38
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return mfaTrustedDeviceRepository.removeById(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean revoke(Long id) {
        ArgumentAssert.notNull(id, "ID不能为空");
        return mfaTrustedDeviceRepository.revoke(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean issueDevice(String tenantId, Long userId, String appId, String deviceHash,
                               String acr, Integer rememberTtlSeconds, String userAgent, String clientIp) {
        if (tenantId == null || userId == null || appId == null || deviceHash == null
                || rememberTtlSeconds == null || rememberTtlSeconds <= 0) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiresAt = now.plusSeconds(rememberTtlSeconds);
        MfaTrustedDevice existing = mfaTrustedDeviceRepository.findByTuple(tenantId, userId, appId, deviceHash);
        if (existing != null) {
            existing.setAcr(acr);
            existing.setIssuedAt(now);
            existing.setExpiresAt(expiresAt);
            existing.setRevokedAt(null);
            existing.setUserAgent(userAgent);
            existing.setClientIp(clientIp);
            return mfaTrustedDeviceRepository.updateById(existing);
        }
        MfaTrustedDevice device = new MfaTrustedDevice()
                .setTenantId(tenantId)
                .setAppId(appId)
                .setUserId(userId)
                .setDeviceHash(deviceHash)
                .setAcr(acr)
                .setUserAgent(userAgent)
                .setClientIp(clientIp)
                .setIssuedAt(now)
                .setExpiresAt(expiresAt);
        return mfaTrustedDeviceRepository.save(device);
    }
}
