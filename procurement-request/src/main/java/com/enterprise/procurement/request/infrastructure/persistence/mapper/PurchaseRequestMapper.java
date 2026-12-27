package com.enterprise.procurement.request.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.PurchaseRequestDO;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface PurchaseRequestMapper extends BaseMapper<PurchaseRequestDO> {
    // 只按申请人查询，状态为空时不加状态过滤；按创建时间倒序并用 id 兜底保证翻页稳定。
    @Select("""
        <script>
        SELECT * FROM purchase_request
        WHERE applicant_id = #{applicantId}
        <if test="status != null">AND status = #{status}</if>
        ORDER BY created_at DESC, id DESC
        LIMIT #{limit} OFFSET #{offset}
        </script>
        """)
    List<PurchaseRequestDO> findPageByApplicantId(@Param("applicantId") Long applicantId,
                                                  @Param("status") String status,
                                                  @Param("limit") int limit,
                                                  @Param("offset") int offset);

    @Select("""
        <script>
        SELECT COUNT(*) FROM purchase_request
        WHERE applicant_id = #{applicantId}
        <if test="status != null">AND status = #{status}</if>
        </script>
        """)
    long countByApplicantId(@Param("applicantId") Long applicantId, @Param("status") String status);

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

    @Update("""
        UPDATE purchase_request SET status = #{targetStatus}, updated_at = #{now}, version = version + 1
        WHERE id = #{id} AND version = #{version} AND status = #{expectedStatus}
        """)
    int updateStatus(@Param("id") Long id, @Param("version") Integer version,
                     @Param("expectedStatus") String expectedStatus,
                     @Param("targetStatus") String targetStatus, @Param("now") LocalDateTime now);

    // 采购服务要求补充时只允许已通过或已处于待补充的申请进入待补充状态，
    // 对应领域规则 PurchaseRequestStatus.acceptsSupplement()，这里的条件用于数据库层并发兜底。
    @Update("""
        UPDATE purchase_request SET status = 'SUPPLEMENT_REQUIRED', updated_at = #{now}, version = version + 1
        WHERE id = #{id} AND status IN ('APPROVED', 'SUPPLEMENT_REQUIRED')
        """)
    int markSupplementRequired(@Param("id") Long id, @Param("now") LocalDateTime now);
}