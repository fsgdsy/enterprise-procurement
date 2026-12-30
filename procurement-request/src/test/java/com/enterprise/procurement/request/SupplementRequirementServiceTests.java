package com.enterprise.procurement.request;

import com.enterprise.procurement.request.api.SupplementRequirementCommand;
import com.enterprise.procurement.request.api.SupplementRequirementCommand.MissingItem;
import com.enterprise.procurement.request.api.SupplementRequirementRejectedException;
import com.enterprise.procurement.request.application.service.SupplementApplicationService;
import com.enterprise.procurement.request.domain.model.SupplementRequest;
import com.enterprise.procurement.request.infrastructure.persistence.RequestPersistence;
import com.enterprise.procurement.request.infrastructure.persistence.SupplementPersistence;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.PurchaseRequestDO;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 同步补充要求需求侧写入用例测试。 */
class SupplementRequirementServiceTests {
    private final FakeSupplementPersistence supplementPersistence = new FakeSupplementPersistence();
    private final FakeRequestPersistence requestPersistence = new FakeRequestPersistence();
    private final SupplementApplicationService service = new SupplementApplicationService(
        supplementPersistence, requestPersistence, JsonMapper.builder().build());

    /** 已通过申请可以写入补充要求并更新申请状态。 */
    @Test
    void approvedRequestWritesSupplementAndUpdatesStatus() {
        requestPersistence.header = header("APPROVED");

        service.requireSupplement(command());

        assertEquals(1, supplementPersistence.inserted.size());
        SupplementRequest saved = supplementPersistence.inserted.get(0);
        assertEquals(1001L, saved.purchaseRequestId());
        assertEquals(5001L, saved.procurementTaskId());
        assertEquals("采购申请信息不完整", saved.reason());
        assertTrue(saved.missingItems().contains("quantity"));
        assertTrue(requestPersistence.marked);
    }

    /** 草稿状态申请拒绝补充要求且不产生任何写入。 */
    @Test
    void draftRequestIsRejectedWithoutWrites() {
        requestPersistence.header = header("DRAFT");

        assertThrows(SupplementRequirementRejectedException.class,
            () -> service.requireSupplement(command()));

        assertTrue(supplementPersistence.inserted.isEmpty());
        assertFalse(requestPersistence.marked);
    }

    /** 构造指定状态的采购申请主表记录。 */
    private static PurchaseRequestDO header(String status) {
        PurchaseRequestDO header = new PurchaseRequestDO();
        header.setId(1001L);
        header.setStatus(status);
        return header;
    }

    /** 构造一条包含缺失数量说明的补充要求命令。 */
    private static SupplementRequirementCommand command() {
        return new SupplementRequirementCommand(1001L, 5001L, "采购申请信息不完整",
            List.of(new MissingItem("quantity", "请确认采购数量")));
    }

    /** 仅记录插入结果的补充要求持久化替身。 */
    private static class FakeSupplementPersistence extends SupplementPersistence {
        private final List<SupplementRequest> inserted = new ArrayList<>();

        /** 使用空 Mapper 构造替身。 */
        FakeSupplementPersistence() {
            super(null);
        }

        /** 记录插入的补充要求领域对象。 */
        @Override
        public void insert(SupplementRequest supplement, LocalDateTime now) {
            inserted.add(supplement);
        }
    }

    /** 仅提供申请主表查询和状态标记的持久化替身。 */
    private static class FakeRequestPersistence extends RequestPersistence {
        private PurchaseRequestDO header;
        private boolean marked;

        /** 使用空持久化组件构造替身。 */
        FakeRequestPersistence() {
            super(null, null, null);
        }

        /** 返回测试预设的申请主表记录。 */
        @Override
        public PurchaseRequestDO findHeader(Long id) {
            return header;
        }

        /** 记录申请状态标记已执行。 */
        @Override
        public void markSupplementRequired(Long id, LocalDateTime now) {
            marked = true;
        }
    }
}
