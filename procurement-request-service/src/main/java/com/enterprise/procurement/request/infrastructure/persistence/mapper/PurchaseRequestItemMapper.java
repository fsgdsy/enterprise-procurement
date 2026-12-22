package com.enterprise.procurement.request.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.PurchaseRequestItemDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PurchaseRequestItemMapper extends BaseMapper<PurchaseRequestItemDO> {
}