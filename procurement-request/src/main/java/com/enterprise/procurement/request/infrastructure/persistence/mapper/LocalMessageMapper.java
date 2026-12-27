package com.enterprise.procurement.request.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.LocalMessageDO;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface LocalMessageMapper extends BaseMapper<LocalMessageDO> {
    @Select("""
        SELECT * FROM request_local_message
        WHERE send_status = 'PENDING'
          AND (next_retry_at IS NULL OR next_retry_at <= #{now})
        ORDER BY id
        LIMIT #{limit}
        """)
    List<LocalMessageDO> findDuePending(@Param("now") LocalDateTime now, @Param("limit") int limit);

    @Update("""
        UPDATE request_local_message SET send_status = 'SENT', sent_at = #{now}, next_retry_at = NULL,
            updated_at = #{now}
        WHERE id = #{id} AND send_status = 'PENDING'
        """)
    int markSent(@Param("id") Long id, @Param("now") LocalDateTime now);

    @Update("""
        UPDATE request_local_message SET send_status = #{status}, retry_count = #{newRetryCount},
            next_retry_at = #{nextRetryAt}, updated_at = #{now}
        WHERE id = #{id} AND send_status = 'PENDING' AND retry_count = #{expectedRetryCount}
        """)
    int updateRetry(@Param("id") Long id, @Param("expectedRetryCount") int expectedRetryCount,
                    @Param("status") String status, @Param("newRetryCount") int newRetryCount,
                    @Param("nextRetryAt") LocalDateTime nextRetryAt, @Param("now") LocalDateTime now);
}
