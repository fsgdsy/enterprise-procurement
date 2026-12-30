package com.enterprise.procurement.purchase.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.procurement.purchase.infrastructure.persistence.dataobject.PurchaseTaskDO;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** purchase_task 表的数据访问接口。 */
@Mapper
public interface PurchaseTaskMapper extends BaseMapper<PurchaseTaskDO> {

    /** 按采购申请 ID 查询任务记录，未找到时返回 null。 */
    @Select("SELECT * FROM purchase_task WHERE purchase_request_id = #{purchaseRequestId}")
    PurchaseTaskDO findByPurchaseRequestId(@Param("purchaseRequestId") Long purchaseRequestId);

    /** 仅当任务处于待处理状态时将其更新为已完成。 */
    @Update("""
        UPDATE purchase_task SET status = 'COMPLETED', updated_at = #{updatedAt}, version = version + 1
        WHERE id = #{id} AND status = 'PENDING_PROCESSING'
        """)
    int markCompleted(@Param("id") Long id, @Param("updatedAt") LocalDateTime updatedAt);
}
