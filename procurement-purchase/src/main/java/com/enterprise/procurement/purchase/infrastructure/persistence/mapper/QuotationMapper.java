package com.enterprise.procurement.purchase.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.procurement.purchase.infrastructure.persistence.dataobject.QuotationDO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** quotation 表的数据访问接口。 */
@Mapper
public interface QuotationMapper extends BaseMapper<QuotationDO> {

    /** 删除指定采购任务的全部报价单。 */
    @Delete("DELETE FROM quotation WHERE purchase_task_id = #{purchaseTaskId}")
    int deleteByPurchaseTaskId(@Param("purchaseTaskId") Long purchaseTaskId);
}
