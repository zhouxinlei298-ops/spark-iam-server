package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProvider;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 社交供应商 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 17:23:16
 */
public interface SocialProviderService {


    /**
     * 社交供应商分页条件查询
     *
     * @param page               分页入参
     * @param socialProviderDto 社交供应商DTO分页查询对象
     * @return Page<SocialProviderVO>
     */
    Page<SocialProviderVO> page(Page<SocialProvider> page, SocialProviderDTO socialProviderDto);


    /**
     * 社交供应商集合条件查询
     *
     * @param socialProviderDto 社交供应商DTO查询对象
     * @return List<SocialProviderVO>
     */
    List<SocialProviderVO> list(SocialProviderDTO socialProviderDto);


    /**
     * 根据id查询社交供应商
     *
     * @param id id
     * @return SocialProviderVO
     */
    SocialProviderVO getById(Long id);

    /**
     * 新增社交供应商
     *
     * @param socialProviderSaveDto 社交供应商新增DTO
     * @return boolean
     */
    boolean save(SocialProviderSaveDTO socialProviderSaveDto);


    /**
     * 修改社交供应商
     *
     * @param socialProviderUpdateDto 社交供应商修改DTO
     * @return boolean
     */
    boolean updateById(SocialProviderUpdateDTO socialProviderUpdateDto);


    /**
     * 根据id删除社交供应商
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

}
