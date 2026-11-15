package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordBlockDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordBlockSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordBlockUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordBlockVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PasswordBlock;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 密码拦截 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-08-29
 */
public interface PasswordBlockService {


    /**
     * 密码拦截分页条件查询
     *
     * @param page              分页入参
     * @param passwordBlockDto 密码拦截DTO分页查询对象
     * @return Page<PasswordBlockVO>
     */
    Page<PasswordBlockVO> page(Page<PasswordBlock> page, PasswordBlockDTO passwordBlockDto);


    /**
     * 密码拦截集合条件查询
     *
     * @param passwordBlockDto 密码拦截DTO查询对象
     * @return List<PasswordBlockVO>
     */
    List<PasswordBlockVO> list(PasswordBlockDTO passwordBlockDto);


    /**
     * 根据id查询密码拦截
     *
     * @param id id
     * @return PasswordBlockVO
     */
    PasswordBlockVO getById(Long id);

    /**
     * 新增密码拦截
     *
     * @param passwordBlockSaveDto 密码拦截新增DTO
     * @return boolean
     */
    boolean save(PasswordBlockSaveDTO passwordBlockSaveDto);


    /**
     * 修改密码拦截
     *
     * @param passwordBlockUpdateDto 密码拦截修改DTO
     * @return boolean
     */
    boolean updateById(PasswordBlockUpdateDTO passwordBlockUpdateDto);


    /**
     * 根据id删除密码拦截
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);


    /**
     * Excel导入
     *
     * @param multipartFile 文件
     * @return Integer
     */
    Integer importExcel(MultipartFile multipartFile);


    /**
     * Excel导出
     *
     * @param passwordBlockDto 密码拦截导出DTO
     * @param response         http response
     */
    void exportData(PasswordBlockDTO passwordBlockDto, HttpServletResponse response);
}
