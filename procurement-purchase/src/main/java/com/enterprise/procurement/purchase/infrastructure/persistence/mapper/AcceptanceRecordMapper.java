package com.enterprise.procurement.purchase.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.procurement.purchase.infrastructure.persistence.dataobject.AcceptanceRecordDO;
import java.math.BigDecimal;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** acceptance_record 表的数据访问接口。 */
@Mapper
public interface AcceptanceRecordMapper extends BaseMapper<AcceptanceRecordDO> {

    /** 统计指定收货记录对应的验收记录数量。 */
    @Select("SELECT COUNT(*) FROM acceptance_record WHERE receipt_record_id = #{receiptRecordId}")
    int countByReceiptRecordId(@Param("receiptRecordId") Long receiptRecordId);

    /** 汇总订单全部验收记录的验货数量。 */
    @Select("""
        SELECT COALESCE(SUM(a.inspected_quantity), 0)
        FROM acceptance_record a
        JOIN receipt_record r ON a.receipt_record_id = r.id
        WHERE r.purchase_order_id = #{purchaseOrderId}
        """)
    BigDecimal sumInspectedByOrderId(@Param("purchaseOrderId") Long purchaseOrderId);

    /** 汇总订单全部验收记录的不合格数量。 */
    @Select("""
        SELECT COALESCE(SUM(a.unqualified_quantity), 0)
        FROM acceptance_record a
        JOIN receipt_record r ON a.receipt_record_id = r.id
        WHERE r.purchase_order_id = #{purchaseOrderId}
        """)
    BigDecimal sumUnqualifiedByOrderId(@Param("purchaseOrderId") Long purchaseOrderId);
}
