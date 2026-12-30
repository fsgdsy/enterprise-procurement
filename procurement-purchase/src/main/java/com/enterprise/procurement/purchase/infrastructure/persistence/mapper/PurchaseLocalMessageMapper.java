package com.enterprise.procurement.purchase.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.procurement.purchase.infrastructure.persistence.dataobject.PurchaseLocalMessageDO;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** purchase_local_message 表的数据访问接口。 */
@Mapper
public interface PurchaseLocalMessageMapper extends BaseMapper<PurchaseLocalMessageDO> {

    /** 查询已到发送时间的待发送消息。 */
    @Select("""
        SELECT * FROM purchase_local_message
        WHERE send_status = 'PENDING'
          AND (next_retry_at IS NULL OR next_retry_at <= #{now})
        ORDER BY id
        LIMIT #{limit}
        """)
    List<PurchaseLocalMessageDO> findDuePending(@Param("now") LocalDateTime now, @Param("limit") int limit);

    /** 仅当消息仍待发送时将其标记为已发送。 */
    @Update("""
        UPDATE purchase_local_message SET send_status = 'SENT', sent_at = #{now}, next_retry_at = NULL,
            updated_at = #{now}
        WHERE id = #{id} AND send_status = 'PENDING'
        """)
    int markSent(@Param("id") Long id, @Param("now") LocalDateTime now);

    /** 按旧重试次数条件更新消息的发送状态和下次重试时间。 */
    @Update("""
        UPDATE purchase_local_message SET send_status = #{status}, retry_count = #{newRetryCount},
            next_retry_at = #{nextRetryAt}, updated_at = #{now}
        WHERE id = #{id} AND send_status = 'PENDING' AND retry_count = #{expectedRetryCount}
        """)
    int updateRetry(@Param("id") Long id, @Param("expectedRetryCount") int expectedRetryCount,
                    @Param("status") String status, @Param("newRetryCount") int newRetryCount,
                    @Param("nextRetryAt") LocalDateTime nextRetryAt, @Param("now") LocalDateTime now);
}
