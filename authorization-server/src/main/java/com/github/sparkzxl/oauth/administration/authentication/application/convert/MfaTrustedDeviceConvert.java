package com.github.sparkzxl.oauth.administration.authentication.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.authentication.application.model.MfaTrustedDeviceDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.MfaTrustedDeviceSaveDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.MfaTrustedDeviceUpdateDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.MfaTrustedDeviceVO;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.MfaTrustedDevice;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * MFA可信设备凭证 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Mapper
public interface MfaTrustedDeviceConvert {

    MfaTrustedDeviceConvert INSTANCE = Mappers.getMapper(MfaTrustedDeviceConvert.class);

    /**
     * mfaTrustedDeviceDto转换为MfaTrustedDevice
     *
     * @param mfaTrustedDeviceDto MFA可信设备凭证DTO对象
     * @return MfaTrustedDevice
     */
    MfaTrustedDevice convertMfaTrustedDevice(MfaTrustedDeviceDTO mfaTrustedDeviceDto);

    /**
     * mfaTrustedDeviceSaveDto转换为MfaTrustedDevice
     *
     * @param mfaTrustedDeviceSaveDto MFA可信设备凭证保存对象
     * @return MfaTrustedDevice
     */
    MfaTrustedDevice convertMfaTrustedDevice(MfaTrustedDeviceSaveDTO mfaTrustedDeviceSaveDto);

    /**
     * mfaTrustedDeviceUpdateDto转换为MfaTrustedDevice
     *
     * @param mfaTrustedDeviceUpdateDto MFA可信设备凭证更新对象
     * @return MfaTrustedDevice
     */
    MfaTrustedDevice convertMfaTrustedDevice(MfaTrustedDeviceUpdateDTO mfaTrustedDeviceUpdateDto);

    /**
     * MfaTrustedDevice转换为MfaTrustedDeviceVO
     *
     * @param mfaTrustedDevice MFA可信设备凭证DTO对象
     * @return MfaTrustedDeviceVO
     */
    MfaTrustedDeviceVO convertMfaTrustedDeviceVo(MfaTrustedDevice mfaTrustedDevice);

    /**
     * mfaTrustedDevice列表转换为MfaTrustedDeviceVO列表
     *
     * @param mfaTrustedDeviceList MFA可信设备凭证列表
     * @return List<MfaTrustedDeviceVO>
     */
    List<MfaTrustedDeviceVO> convertMfaTrustedDeviceVoList(List<MfaTrustedDevice> mfaTrustedDeviceList);

    /**
     * MFA可信设备凭证分页对象转换为MfaTrustedDeviceVO分页对象
     *
     * @param mfaTrustedDevicePage MFA可信设备凭证分页对象
     * @return Page<MfaTrustedDeviceVO>
     */
    Page<MfaTrustedDeviceVO> convertMfaTrustedDeviceVoPage(Page<MfaTrustedDevice> mfaTrustedDevicePage);
}
