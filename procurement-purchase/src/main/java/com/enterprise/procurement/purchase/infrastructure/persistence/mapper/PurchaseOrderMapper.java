package com.enterprise.procurement.purchase.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.procurement.purchase.infrastructure.persistence.dataobject.PurchaseOrderDO;
import org.apache.ibatis.annotations.Mapper;

/** purchase_order 表的数据访问接口。 */
@Mapper
public interface PurchaseOrderMapper extends BaseMapper<PurchaseOrderDO> {
}
