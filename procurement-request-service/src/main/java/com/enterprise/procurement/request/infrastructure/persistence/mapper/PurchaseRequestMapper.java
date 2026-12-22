package com.enterprise.procurement.request.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.PurchaseRequestDO;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface PurchaseRequestMapper extends BaseMapper<PurchaseRequestDO> {
    // 同时校验旧状态和版本，影响行数为 0 时由调用方回滚并报告冲突。
    @Update("""
        UPDATE purchase_request SET reason = #{reason}, updated_at = #{now}, version = version + 1
        WHERE id = #{id} AND version = #{version} AND status = #{status}
        """)
    int updateContent(@Param("id") Long id, @Param("version") Integer version,
                      @Param("status") String status, @Param("reason") String reason,
                      @Param("now") LocalDateTime now);

    @Update("""
        UPDATE purchase_request SET status = 'PENDING_APPROVAL', submitted_at = #{now},
            updated_at = #{now}, version = version + 1
        WHERE id = #{id} AND version = #{version} AND status = #{status}
        """)
    int submit(@Param("id") Long id, @Param("version") Integer version,
               @Param("status") String status, @Param("now") LocalDateTime now);
}