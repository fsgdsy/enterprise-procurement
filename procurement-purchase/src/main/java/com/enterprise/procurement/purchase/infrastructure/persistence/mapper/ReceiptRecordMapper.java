package com.enterprise.procurement.purchase.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.procurement.purchase.infrastructure.persistence.dataobject.ReceiptRecordDO;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** receipt_record 表的数据访问接口。 */
@Mapper
public interface ReceiptRecordMapper extends BaseMapper<ReceiptRecordDO> {

    /** 按订单查询最后一条收货记录，不存在时返回 null。 */
    @Select("""
        SELECT * FROM receipt_record
        WHERE purchase_order_id = #{purchaseOrderId} AND is_last = 1
        ORDER BY id DESC LIMIT 1
        """)
    ReceiptRecordDO findLastByOrderId(@Param("purchaseOrderId") Long purchaseOrderId);

    /** 判断订单是否已经登记过最后一条收货记录。 */
    @Select("SELECT COUNT(*) FROM receipt_record WHERE purchase_order_id = #{purchaseOrderId} AND is_last = 1")
    int countLastByOrderId(@Param("purchaseOrderId") Long purchaseOrderId);

    /** 汇总订单当前全部收货记录的实际收货数量。 */
    @Select("SELECT COALESCE(SUM(received_quantity), 0) FROM receipt_record WHERE purchase_order_id = #{purchaseOrderId}")
    BigDecimal sumReceivedByOrderId(@Param("purchaseOrderId") Long purchaseOrderId);

    /** 仅当收货记录仍待验收时将其更新为已验收。 */
    @Update("""
        UPDATE receipt_record SET acceptance_status = 'ACCEPTED', updated_at = #{updatedAt}
        WHERE id = #{id} AND acceptance_status = 'PENDING_ACCEPTANCE'
        """)
    int markAccepted(@Param("id") Long id, @Param("updatedAt") LocalDateTime updatedAt);

    /** 按验收状态分页查询收货记录，按收货时间和 ID 升序。 */
    @Select("""
        SELECT * FROM receipt_record
        WHERE acceptance_status = #{acceptanceStatus}
        ORDER BY received_at ASC, id ASC
        LIMIT #{limit} OFFSET #{offset}
        """)
    List<ReceiptRecordDO> findPageByStatus(@Param("acceptanceStatus") String acceptanceStatus,
                                           @Param("limit") int limit, @Param("offset") int offset);

    /** 统计指定验收状态的收货记录总数。 */
    @Select("SELECT COUNT(*) FROM receipt_record WHERE acceptance_status = #{acceptanceStatus}")
    long countByStatus(@Param("acceptanceStatus") String acceptanceStatus);
}
