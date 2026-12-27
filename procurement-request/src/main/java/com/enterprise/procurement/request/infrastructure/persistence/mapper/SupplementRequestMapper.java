package com.enterprise.procurement.request.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.SupplementRequestDO;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface SupplementRequestMapper extends BaseMapper<SupplementRequestDO> {
    @Select("""
        SELECT * FROM supplement_request
        WHERE purchase_request_id = #{purchaseRequestId}
        ORDER BY created_at, id
        """)
    List<SupplementRequestDO> findByPurchaseRequestId(@Param("purchaseRequestId") Long purchaseRequestId);

    @Select("""
        SELECT * FROM supplement_request
        WHERE source_event_id = #{sourceEventId}
        """)
    SupplementRequestDO findBySourceEventId(@Param("sourceEventId") String sourceEventId);

    @Update("""
        UPDATE supplement_request SET status = 'COMPLETED', completed_at = #{now}, updated_at = #{now}
        WHERE id = #{id} AND status = 'PENDING'
        """)
    int completePending(@Param("id") Long id, @Param("now") LocalDateTime now);
}
