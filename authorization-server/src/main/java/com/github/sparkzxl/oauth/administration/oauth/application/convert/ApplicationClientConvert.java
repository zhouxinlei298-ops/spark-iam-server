package com.github.sparkzxl.oauth.administration.oauth.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientVO;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 应用客户端配置 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-26
 */
@Mapper
public interface ApplicationClientConvert {

    ApplicationClientConvert INSTANCE = Mappers.getMapper(ApplicationClientConvert.class);

    /**
     * applicationClientDto转换为ApplicationClient
     *
     * @param applicationClientDto 应用客户端配置DTO对象
     * @return ApplicationClient
     */
    ApplicationClient convertApplicationClient(ApplicationClientDTO applicationClientDto);

    /**
     * applicationClientSaveDto转换为ApplicationClient
     *
     * @param applicationClientSaveDto 应用客户端配置保存对象
     * @return ApplicationClient
     */
    ApplicationClient convertApplicationClient(ApplicationClientSaveDTO applicationClientSaveDto);

    /**
     * applicationClientUpdateDto转换为ApplicationClient
     *
     * @param applicationClientUpdateDto 应用客户端配置更新对象
     * @return ApplicationClient
     */
    ApplicationClient convertApplicationClient(ApplicationClientUpdateDTO applicationClientUpdateDto);

    /**
     * ApplicationClient转换为ApplicationClientVO
     *
     * @param applicationClient 应用客户端配置DTO对象
     * @return ApplicationClientVO
     */
    ApplicationClientVO convertApplicationClientVo(ApplicationClient applicationClient);

    /**
     * applicationClient列表转换为ApplicationClientVO列表
     *
     * @param applicationClientList 应用客户端配置列表
     * @return List<ApplicationClientVO>
     */
    List<ApplicationClientVO> convertApplicationClientVoList(List<ApplicationClient> applicationClientList);

    /**
     * 应用客户端配置分页对象转换为ApplicationClientVO分页对象
     *
     * @param applicationClientPage 应用客户端配置分页对象
     * @return Page<ApplicationClientVO>
     */
    Page<ApplicationClientVO> convertApplicationClientVoPage(Page<ApplicationClient> applicationClientPage);
}
