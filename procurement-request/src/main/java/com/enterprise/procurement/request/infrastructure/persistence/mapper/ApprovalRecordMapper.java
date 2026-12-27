package com.enterprise.procurement.request.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.ApprovalRecordDO;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.ApprovalRecordDetailDO;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ApprovalRecordMapper extends BaseMapper<ApprovalRecordDO> {
    @Select("""
        SELECT ar.id, ar.approval_task_id, t.node_order, t.node_code, t.node_name,
               ar.approver_id, ar.approver_name, ar.result, ar.comment, ar.approved_at
        FROM approval_record ar
        JOIN approval_task t ON t.id = ar.approval_task_id
        WHERE ar.purchase_request_id = #{purchaseRequestId}
        ORDER BY ar.approved_at, ar.id
        """)
    List<ApprovalRecordDetailDO> findDetailsByPurchaseRequestId(
        @Param("purchaseRequestId") Long purchaseRequestId);
}
