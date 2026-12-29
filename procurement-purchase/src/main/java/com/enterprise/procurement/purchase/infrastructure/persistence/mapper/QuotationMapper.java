package com.enterprise.procurement.purchase.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.procurement.purchase.infrastructure.persistence.dataobject.QuotationDO;
import org.apache.ibatis.annotations.Mapper;

/** quotation 表的数据访问接口。 */
@Mapper
public interface QuotationMapper extends BaseMapper<QuotationDO> {
}
