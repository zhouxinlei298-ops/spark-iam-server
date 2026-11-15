package com.github.sparkzxl.oauth.administration.principal.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordBlockDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordBlockSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordBlockUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordBlockVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PasswordBlock;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 密码拦截 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-08-29
 */
@Mapper
public interface PasswordBlockConvert {

    PasswordBlockConvert INSTANCE = Mappers.getMapper(PasswordBlockConvert.class);

    /**
     * passwordBlockDto转换为PasswordBlock
     *
     * @param passwordBlockDto 密码拦截DTO对象
     * @return PasswordBlock
     */
    PasswordBlock convertPasswordBlock(PasswordBlockDTO passwordBlockDto);

    /**
     * passwordBlockSaveDto转换为PasswordBlock
     *
     * @param passwordBlockSaveDto 密码拦截保存对象
     * @return PasswordBlock
     */
    PasswordBlock convertPasswordBlock(PasswordBlockSaveDTO passwordBlockSaveDto);

    /**
     * passwordBlockUpdateDto转换为PasswordBlock
     *
     * @param passwordBlockUpdateDto 密码拦截更新对象
     * @return PasswordBlock
     */
    PasswordBlock convertPasswordBlock(PasswordBlockUpdateDTO passwordBlockUpdateDto);

    /**
     * PasswordBlock转换为PasswordBlockVO
     *
     * @param passwordBlock 密码拦截DTO对象
     * @return PasswordBlockVO
     */
    PasswordBlockVO convertPasswordBlockVo(PasswordBlock passwordBlock);

    /**
     * passwordBlock列表转换为PasswordBlockVO列表
     *
     * @param passwordBlockList 密码拦截列表
     * @return List<PasswordBlockVO>
     */
    List<PasswordBlockVO> convertPasswordBlockVoList(List<PasswordBlock> passwordBlockList);

    /**
     * 密码拦截分页对象转换为PasswordBlockVO分页对象
     *
     * @param passwordBlockPage 密码拦截分页对象
     * @return Page<PasswordBlockVO>
     */
    Page<PasswordBlockVO> convertPasswordBlockVoPage(Page<PasswordBlock> passwordBlockPage);
}
