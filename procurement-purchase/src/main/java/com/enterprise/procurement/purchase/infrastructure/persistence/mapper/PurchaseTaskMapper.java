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

    /** 仅当任务尚无订单时将其更新为等待补充，已等待补充时可重复提交。 */
    @Update("""
        UPDATE purchase_task SET status = 'SUPPLEMENT_REQUIRED', updated_at = #{updatedAt}, version = version + 1
        WHERE id = #{id} AND status IN ('PENDING_PROCESSING', 'SUPPLEMENT_REQUIRED')
        """)
    int markSupplementRequired(@Param("id") Long id, @Param("updatedAt") LocalDateTime updatedAt);

    /** 补充后重新审批通过时，按旧轮次和待补充状态条件更新审批轮次并恢复待处理。 */
    @Update("""
        UPDATE purchase_task SET approval_round = #{newApprovalRound}, status = 'PENDING_PROCESSING',
            updated_at = #{updatedAt}, version = version + 1
        WHERE id = #{id} AND approval_round = #{expectedApprovalRound} AND status = 'SUPPLEMENT_REQUIRED'
        """)
    int refreshForSupplement(@Param("id") Long id, @Param("expectedApprovalRound") int expectedApprovalRound,
                             @Param("newApprovalRound") int newApprovalRound,
                             @Param("updatedAt") LocalDateTime updatedAt);
}
