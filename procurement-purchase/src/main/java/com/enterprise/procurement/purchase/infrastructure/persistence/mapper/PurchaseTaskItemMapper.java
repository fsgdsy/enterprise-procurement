package com.enterprise.procurement.purchase.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.procurement.purchase.infrastructure.persistence.dataobject.PurchaseTaskItemDO;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** purchase_task_item 表的数据访问接口。 */
@Mapper
public interface PurchaseTaskItemMapper extends BaseMapper<PurchaseTaskItemDO> {

    /** 按采购任务 ID 查询全部任务项 ID。 */
    @Select("SELECT id FROM purchase_task_item WHERE purchase_task_id = #{purchaseTaskId}")
    List<Long> findIdsByPurchaseTaskId(@Param("purchaseTaskId") Long purchaseTaskId);
}
