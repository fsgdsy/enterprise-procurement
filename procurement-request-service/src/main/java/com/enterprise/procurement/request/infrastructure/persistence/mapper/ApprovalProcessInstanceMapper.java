package com.enterprise.procurement.request.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.ApprovalProcessInstanceDO;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ApprovalProcessInstanceMapper extends BaseMapper<ApprovalProcessInstanceDO> {
    @Select("SELECT COALESCE(MAX(round_no), 0) FROM approval_process_instance WHERE purchase_request_id = #{purchaseRequestId}")
    int findMaxRoundNo(@Param("purchaseRequestId") Long purchaseRequestId);

    @Select("""
        SELECT * FROM approval_process_instance
        WHERE purchase_request_id = #{purchaseRequestId}
        ORDER BY round_no DESC LIMIT 1
        """)
    ApprovalProcessInstanceDO findLatestByPurchaseRequestId(@Param("purchaseRequestId") Long purchaseRequestId);

    @Update("""
        UPDATE approval_process_instance SET status = #{status}, ended_at = #{endedAt}, updated_at = #{now}
        WHERE id = #{id} AND status = 'IN_PROGRESS'
        """)
    int finish(@Param("id") Long id, @Param("status") String status,
               @Param("endedAt") LocalDateTime endedAt, @Param("now") LocalDateTime now);
}
