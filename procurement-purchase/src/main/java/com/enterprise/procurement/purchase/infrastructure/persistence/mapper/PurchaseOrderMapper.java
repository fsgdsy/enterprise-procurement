package com.enterprise.procurement.purchase.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.procurement.purchase.infrastructure.persistence.dataobject.PurchaseOrderDO;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** purchase_order 表的数据访问接口。 */
@Mapper
public interface PurchaseOrderMapper extends BaseMapper<PurchaseOrderDO> {

    /** 按订单 ID 加行锁查询订单，用于串行化同一订单的收货登记。 */
    @Select("SELECT * FROM purchase_order WHERE id = #{id} FOR UPDATE")
    PurchaseOrderDO findByIdForUpdate(@Param("id") Long id);

    /** 仅当订单仍待收货时将其更新为配送中。 */
    @Update("""
        UPDATE purchase_order SET status = 'DELIVERING', updated_at = #{updatedAt}, version = version + 1
        WHERE id = #{id} AND status = 'PENDING_DELIVERY'
        """)
    int markDelivering(@Param("id") Long id, @Param("updatedAt") LocalDateTime updatedAt);

    /** 仅当订单仍在配送中时将其更新为交付完成并记录完成时间。 */
    @Update("""
        UPDATE purchase_order SET status = 'DELIVERY_COMPLETED', delivery_completed_at = #{completedAt},
            updated_at = #{updatedAt}, version = version + 1
        WHERE id = #{id} AND status = 'DELIVERING'
        """)
    int markDeliveryCompleted(@Param("id") Long id, @Param("completedAt") LocalDateTime completedAt,
                              @Param("updatedAt") LocalDateTime updatedAt);
}
