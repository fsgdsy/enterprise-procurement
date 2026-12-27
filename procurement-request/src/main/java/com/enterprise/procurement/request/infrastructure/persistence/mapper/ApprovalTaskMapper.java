package com.enterprise.procurement.request.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.ApprovalTaskDO;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.ApprovalTodoDO;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ApprovalTaskMapper extends BaseMapper<ApprovalTaskDO> {
    @Select("""
        SELECT * FROM approval_task
        WHERE process_instance_id = #{processInstanceId}
        ORDER BY node_order
        """)
    List<ApprovalTaskDO> findByProcessInstanceId(@Param("processInstanceId") Long processInstanceId);

    @Update("""
        UPDATE approval_task SET status = #{status}, completed_at = #{now}, updated_at = #{now}
        WHERE id = #{taskId} AND approver_id = #{approverId} AND status = 'ACTIVE'
        """)
    int completeActiveTask(@Param("taskId") Long taskId, @Param("approverId") Long approverId,
                           @Param("status") String status, @Param("now") LocalDateTime now);

    @Update("""
        UPDATE approval_task SET status = 'ACTIVE', activated_at = #{now}, updated_at = #{now}
        WHERE id = #{taskId} AND status = 'WAITING'
        """)
    int activateWaitingTask(@Param("taskId") Long taskId, @Param("now") LocalDateTime now);

    @Update("""
        UPDATE approval_task SET status = 'CANCELLED', completed_at = #{now}, updated_at = #{now}
        WHERE process_instance_id = #{processInstanceId} AND status = 'WAITING'
        """)
    int cancelWaitingTasks(@Param("processInstanceId") Long processInstanceId, @Param("now") LocalDateTime now);

    // 只返回当前审批人的激活任务，先激活的先排在前面，用 id 兜底保证翻页稳定。
    @Select("""
        SELECT t.id AS task_id, t.process_instance_id, i.purchase_request_id, i.round_no,
               t.node_order, t.node_code, t.node_name, t.approver_id, t.approver_name,
               t.activated_at, r.request_no, r.applicant_id, r.applicant_name,
               r.department_id, r.department_name, r.reason, r.status AS request_status, r.submitted_at
        FROM approval_task t
        JOIN approval_process_instance i ON i.id = t.process_instance_id
        JOIN purchase_request r ON r.id = i.purchase_request_id
        WHERE t.approver_id = #{approverId} AND t.status = 'ACTIVE'
        ORDER BY t.activated_at ASC, t.id ASC
        LIMIT #{limit} OFFSET #{offset}
        """)
    List<ApprovalTodoDO> findTodoPageByApproverId(@Param("approverId") Long approverId,
                                                  @Param("limit") int limit,
                                                  @Param("offset") int offset);

    @Select("""
        SELECT COUNT(*) FROM approval_task
        WHERE approver_id = #{approverId} AND status = 'ACTIVE'
        """)
    long countTodoByApproverId(@Param("approverId") Long approverId);

    @Select("""
        SELECT COUNT(*)
        FROM approval_task t
        JOIN approval_process_instance i ON i.id = t.process_instance_id
        WHERE i.purchase_request_id = #{purchaseRequestId} AND t.approver_id = #{approverId}
        """)
    int countByRequestAndApprover(@Param("purchaseRequestId") Long purchaseRequestId,
                                  @Param("approverId") Long approverId);
}
