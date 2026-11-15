package com.github.sparkzxl.oauth.administration.oauth.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVO;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 应用信息 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-05-05
 */
@Mapper
public interface ApplicationConvert {

    ApplicationConvert INSTANCE = Mappers.getMapper(ApplicationConvert.class);

    /**
     * applicationDto转换为Application
     *
     * @param applicationDto 应用信息DTO对象
     * @return Application
     */
    Application convertApplication(ApplicationDTO applicationDto);

    /**
     * applicationSaveDto转换为Application
     *
     * @param applicationSaveDto 应用信息保存对象
     * @return Application
     */
    Application convertApplication(ApplicationSaveDTO applicationSaveDto);

    /**
     * applicationUpdateDto转换为Application
     *
     * @param applicationUpdateDto 应用信息更新对象
     * @return Application
     */
    Application convertApplication(ApplicationUpdateDTO applicationUpdateDto);

    /**
     * Application转换为ApplicationVO
     *
     * @param application 应用信息DTO对象
     * @return ApplicationVO
     */
    ApplicationVO convertApplicationVo(Application application);

    /**
     * application列表转换为ApplicationVO列表
     *
     * @param applicationList 应用信息列表
     * @return List<ApplicationVO>
     */
    List<ApplicationVO> convertApplicationVoList(List<Application> applicationList);

    /**
     * 应用信息分页对象转换为ApplicationVO分页对象
     *
     * @param applicationPage 应用信息分页对象
     * @return Page<ApplicationVO>
     */
    Page<ApplicationVO> convertApplicationVoPage(Page<Application> applicationPage);
}
