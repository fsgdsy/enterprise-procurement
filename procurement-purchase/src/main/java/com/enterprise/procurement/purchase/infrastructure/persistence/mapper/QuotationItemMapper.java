package com.enterprise.procurement.purchase.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.procurement.purchase.infrastructure.persistence.dataobject.QuotationItemDO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** quotation_item 表的数据访问接口。 */
@Mapper
public interface QuotationItemMapper extends BaseMapper<QuotationItemDO> {

    /** 删除指定采购任务下全部报价单的报价明细。 */
    @Delete("""
        DELETE FROM quotation_item
        WHERE quotation_id IN (SELECT id FROM quotation WHERE purchase_task_id = #{purchaseTaskId})
        """)
    int deleteByPurchaseTaskId(@Param("purchaseTaskId") Long purchaseTaskId);
}
