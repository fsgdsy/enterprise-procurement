package com.enterprise.procurement.purchase.application.service;

import com.enterprise.procurement.common.error.BusinessException;
import com.enterprise.procurement.common.error.ErrorCode;
import com.enterprise.procurement.identity.api.CurrentUser;
import com.enterprise.procurement.identity.api.Role;
import com.enterprise.procurement.purchase.domain.enums.PurchaseOrderStatus;
import com.enterprise.procurement.purchase.domain.enums.PurchaseTaskStatus;
import com.enterprise.procurement.purchase.domain.model.PurchaseOrder;
import com.enterprise.procurement.purchase.infrastructure.client.SupplierClient;
import com.enterprise.procurement.purchase.infrastructure.client.SupplierInfo;
import com.enterprise.procurement.purchase.infrastructure.persistence.PurchaseOrderPersistence;
import com.enterprise.procurement.purchase.infrastructure.persistence.PurchaseTaskPersistence;
import com.enterprise.procurement.purchase.infrastructure.persistence.QuotationPersistence;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 创建订单用例，校验全部任务项的报价选择与供应商资格后按整笔任务原子创建订单。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderCreationService {
    private static final String QUALIFICATION_APPROVED = "APPROVED";
    private static final String COOPERATION_ACTIVE = "ACTIVE";

    private final PurchaseTaskPersistence purchaseTaskPersistence;
    private final QuotationPersistence quotationPersistence;
    private final SupplierClient supplierClient;
    private final PurchaseOrderPersistence purchaseOrderPersistence;

    /** 为任务全部任务项各创建一笔订单，成功后把任务置为已完成。 */
    @Transactional
    public OrderCreationResult create(Long purchaseTaskId, List<OrderSelectionCommand> selections,
                                      CurrentUser currentUser) {
        if (!currentUser.hasRole(Role.PROCUREMENT_STAFF)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅采购人员可以创建订单");
        }
        PurchaseTaskPersistence.TaskDetail task = purchaseTaskPersistence.findDetailById(purchaseTaskId)
            .orElseThrow(PurchaseTaskNotFoundException::new);
        if (task.status() != PurchaseTaskStatus.PENDING_PROCESSING) {
            throw new BusinessException(ErrorCode.STATE_CONFLICT, "采购任务当前状态不允许创建订单，请刷新后重试");
        }
        validateSelections(task, selections);

        Map<Long, QuotationPersistence.QuotationOption> optionsByQuotationItemId = new HashMap<>();
        for (QuotationPersistence.QuotationOption option : quotationPersistence.findOptionsByTaskId(purchaseTaskId)) {
            optionsByQuotationItemId.put(option.quotationItemId(), option);
        }
        Map<Long, QuotationPersistence.QuotationOption> selectedOptionsByTaskItemId = new LinkedHashMap<>();
        for (OrderSelectionCommand selection : selections) {
            QuotationPersistence.QuotationOption option = optionsByQuotationItemId.get(selection.quotationItemId());
            if (option == null || !option.purchaseTaskItemId().equals(selection.purchaseTaskItemId())) {
                throw new IllegalArgumentException("报价明细不存在、不属于当前任务或与任务项不匹配，请重新选择报价："
                    + selection.quotationItemId());
            }
            selectedOptionsByTaskItemId.put(selection.purchaseTaskItemId(), option);
        }

        Map<Long, Optional<SupplierInfo>> supplierCache = new HashMap<>();
        Map<Long, SupplierInfo> eligibleSuppliersById = new HashMap<>();
        List<OrderCreationRejectedException.RejectedSelection> invalidSelections = new ArrayList<>();
        for (PurchaseTaskPersistence.TaskItemDetail taskItem : task.items()) {
            QuotationPersistence.QuotationOption option = selectedOptionsByTaskItemId.get(taskItem.id());
            SupplierInfo supplier = supplierCache.computeIfAbsent(option.supplierId(), supplierClient::findById)
                .orElse(null);
            if (!isEligible(supplier)) {
                invalidSelections.add(new OrderCreationRejectedException.RejectedSelection(taskItem.id(),
                    taskItem.itemName(), option.quotationItemId(), option.supplierId(),
                    supplier == null ? null : supplier.supplierName(),
                    supplier == null ? null : supplier.qualificationStatus(),
                    supplier == null ? null : supplier.cooperationStatus(), rejectionReason(supplier)));
            } else {
                eligibleSuppliersById.put(option.supplierId(), supplier);
            }
        }
        if (!invalidSelections.isEmpty()) {
            throw new OrderCreationRejectedException(purchaseTaskId, invalidSelections);
        }

        List<PurchaseOrder> orders = new ArrayList<>();
        for (PurchaseTaskPersistence.TaskItemDetail taskItem : task.items()) {
            QuotationPersistence.QuotationOption option = selectedOptionsByTaskItemId.get(taskItem.id());
            SupplierInfo supplier = eligibleSuppliersById.get(option.supplierId());
            orders.add(new PurchaseOrder(purchaseTaskId, taskItem.id(), option.quotationItemId(),
                supplier.supplierId(), supplier.supplierName(), "PO" + purchaseTaskId + "-" + taskItem.id(),
                taskItem.quantity(), option.unitPrice(), PurchaseOrderStatus.PENDING_DELIVERY));
        }
        if (!purchaseTaskPersistence.markCompleted(purchaseTaskId)) {
            throw new BusinessException(ErrorCode.STATE_CONFLICT, "采购任务状态已变更，请刷新后重试");
        }
        List<PurchaseOrderPersistence.SavedOrder> savedOrders = purchaseOrderPersistence.createAll(orders);
        log.info("订单创建成功 purchaseTaskId={}, orderCount={}, operatorId={}",
            purchaseTaskId, savedOrders.size(), currentUser.userId());
        return toResult(purchaseTaskId, savedOrders);
    }

    /** 校验选择项非空、无重复、无多余任务项且恰好覆盖全部任务项。 */
    private static void validateSelections(PurchaseTaskPersistence.TaskDetail task,
                                           List<OrderSelectionCommand> selections) {
        if (selections == null || selections.isEmpty() || selections.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("订单选择项不能为空");
        }
        Map<Long, PurchaseTaskPersistence.TaskItemDetail> taskItemsById = new HashMap<>();
        for (PurchaseTaskPersistence.TaskItemDetail taskItem : task.items()) {
            taskItemsById.put(taskItem.id(), taskItem);
        }
        Set<Long> selectedTaskItemIds = new HashSet<>();
        for (OrderSelectionCommand selection : selections) {
            if (selection.purchaseTaskItemId() == null || selection.quotationItemId() == null) {
                throw new IllegalArgumentException("任务项 ID 和报价明细 ID 不能为空");
            }
            if (!taskItemsById.containsKey(selection.purchaseTaskItemId())) {
                throw new IllegalArgumentException("选择项包含不存在或不属于该任务的任务项："
                    + selection.purchaseTaskItemId());
            }
            if (!selectedTaskItemIds.add(selection.purchaseTaskItemId())) {
                throw new IllegalArgumentException("同一任务项只能选择一条报价明细："
                    + selection.purchaseTaskItemId());
            }
        }
        List<Long> missingTaskItemIds = taskItemsById.keySet().stream()
            .filter(taskItemId -> !selectedTaskItemIds.contains(taskItemId))
            .sorted()
            .toList();
        if (!missingTaskItemIds.isEmpty()) {
            throw new IllegalArgumentException("必须为全部任务项选择报价明细，缺少任务项：" + missingTaskItemIds);
        }
    }

    /** 判断供应商是否存在且资质与合作状态同时满足建单要求。 */
    private static boolean isEligible(SupplierInfo supplier) {
        return supplier != null
            && QUALIFICATION_APPROVED.equals(supplier.qualificationStatus())
            && COOPERATION_ACTIVE.equals(supplier.cooperationStatus());
    }

    /** 根据供应商信息生成报价失效原因，供应商不存在时返回无法查询提示。 */
    private static String rejectionReason(SupplierInfo supplier) {
        if (supplier == null) {
            return "供应商信息无法查询，请重新选择报价";
        }
        List<String> problems = new ArrayList<>();
        if (!QUALIFICATION_APPROVED.equals(supplier.qualificationStatus())) {
            problems.add("供应商资质状态为 " + supplier.qualificationStatus());
        }
        if (!COOPERATION_ACTIVE.equals(supplier.cooperationStatus())) {
            problems.add("供应商合作状态为 " + supplier.cooperationStatus());
        }
        return String.join("，", problems) + "，不满足建单要求，请重新选择报价";
    }

    /** 把落库订单转换成应用层创建结果。 */
    private static OrderCreationResult toResult(Long purchaseTaskId,
                                                List<PurchaseOrderPersistence.SavedOrder> savedOrders) {
        List<OrderCreationResult.OrderResult> orders = savedOrders.stream()
            .map(saved -> {
                PurchaseOrder order = saved.order();
                return new OrderCreationResult.OrderResult(saved.orderId(), order.orderNo(),
                    order.purchaseTaskItemId(), order.quotationItemId(), order.supplierId(), order.supplierName(),
                    order.orderedQuantity(), order.unitPrice(), order.status());
            })
            .toList();
        return new OrderCreationResult(purchaseTaskId, PurchaseTaskStatus.COMPLETED, orders);
    }
}
