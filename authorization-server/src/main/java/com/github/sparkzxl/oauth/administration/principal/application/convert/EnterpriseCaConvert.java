package com.github.sparkzxl.oauth.administration.principal.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.EnterpriseCaDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.EnterpriseCaSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.EnterpriseCaUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.EnterpriseCaVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.EnterpriseCa;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 企业CA信息表 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-08-26
 */
@Mapper
public interface EnterpriseCaConvert {

    EnterpriseCaConvert INSTANCE = Mappers.getMapper(EnterpriseCaConvert.class);

    /**
     * enterpriseCaDto转换为EnterpriseCa
     *
     * @param enterpriseCaDto 企业CA信息表DTO对象
     * @return EnterpriseCa
     */
    EnterpriseCa convertEnterpriseCa(EnterpriseCaDTO enterpriseCaDto);

    /**
     * enterpriseCaSaveDto转换为EnterpriseCa
     *
     * @param enterpriseCaSaveDto 企业CA信息表保存对象
     * @return EnterpriseCa
     */
    EnterpriseCa convertEnterpriseCa(EnterpriseCaSaveDTO enterpriseCaSaveDto);

    /**
     * enterpriseCaUpdateDto转换为EnterpriseCa
     *
     * @param enterpriseCaUpdateDto 企业CA信息表更新对象
     * @return EnterpriseCa
     */
    EnterpriseCa convertEnterpriseCa(EnterpriseCaUpdateDTO enterpriseCaUpdateDto);

    /**
     * EnterpriseCa转换为EnterpriseCaVO
     *
     * @param enterpriseCa 企业CA信息表DTO对象
     * @return EnterpriseCaVO
     */
    EnterpriseCaVO convertEnterpriseCaVo(EnterpriseCa enterpriseCa);

    /**
     * enterpriseCa列表转换为EnterpriseCaVO列表
     *
     * @param enterpriseCaList 企业CA信息表列表
     * @return List<EnterpriseCaVO>
     */
    List<EnterpriseCaVO> convertEnterpriseCaVoList(List<EnterpriseCa> enterpriseCaList);

    /**
     * 企业CA信息表分页对象转换为EnterpriseCaVO分页对象
     *
     * @param enterpriseCaPage 企业CA信息表分页对象
     * @return Page<EnterpriseCaVO>
     */
    Page<EnterpriseCaVO> convertEnterpriseCaVoPage(Page<EnterpriseCa> enterpriseCaPage);
}
