package com.enterprise.procurement.purchase.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.procurement.purchase.infrastructure.persistence.dataobject.PurchaseTaskItemDO;
import org.apache.ibatis.annotations.Mapper;

/** purchase_task_item 表的数据访问接口。 */
@Mapper
public interface PurchaseTaskItemMapper extends BaseMapper<PurchaseTaskItemDO> {
}
