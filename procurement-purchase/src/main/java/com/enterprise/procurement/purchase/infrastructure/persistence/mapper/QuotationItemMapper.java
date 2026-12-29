package com.enterprise.procurement.purchase.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.procurement.purchase.infrastructure.persistence.dataobject.QuotationItemDO;
import org.apache.ibatis.annotations.Mapper;

/** quotation_item 表的数据访问接口。 */
@Mapper
public interface QuotationItemMapper extends BaseMapper<QuotationItemDO> {
}
