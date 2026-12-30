package com.enterprise.procurement.purchase.infrastructure.client;

import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** 供应商查询的固定数据桩，提供合格、资质不合格和合作状态不满足三类数据。 */
@Component
public class StubSupplierClient implements SupplierClient {
    private static final Map<Long, SupplierInfo> SUPPLIERS = Map.of(
        2001L, new SupplierInfo(2001L, "华东办公设备有限公司", "APPROVED", "ACTIVE"),
        2002L, new SupplierInfo(2002L, "北方电子科技有限公司", "PENDING", "ACTIVE"),
        2003L, new SupplierInfo(2003L, "南方物资有限公司", "APPROVED", "SUSPENDED")
    );

    /** 从固定数据桩中按供应商 ID 返回供应商信息。 */
    @Override
    public Optional<SupplierInfo> findById(Long supplierId) {
        return Optional.ofNullable(SUPPLIERS.get(supplierId));
    }
}
