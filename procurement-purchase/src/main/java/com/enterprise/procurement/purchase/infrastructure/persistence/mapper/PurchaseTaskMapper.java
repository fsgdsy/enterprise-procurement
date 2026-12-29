package com.enterprise.procurement.purchase.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.procurement.purchase.infrastructure.persistence.dataobject.PurchaseTaskDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** purchase_task 表的数据访问接口。 */
@Mapper
public interface PurchaseTaskMapper extends BaseMapper<PurchaseTaskDO> {

    /** 按采购申请 ID 查询任务记录，未找到时返回 null。 */
    @Select("SELECT * FROM purchase_task WHERE purchase_request_id = #{purchaseRequestId}")
    PurchaseTaskDO findByPurchaseRequestId(@Param("purchaseRequestId") Long purchaseRequestId);
}
