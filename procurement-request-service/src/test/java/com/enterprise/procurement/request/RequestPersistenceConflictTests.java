package com.enterprise.procurement.request;

import com.enterprise.procurement.request.domain.model.PurchaseRequestItem;
import com.enterprise.procurement.request.infrastructure.persistence.RequestNumberGenerator;
import com.enterprise.procurement.request.infrastructure.persistence.RequestPersistence;
import com.enterprise.procurement.request.infrastructure.persistence.RequestWriteConflictException;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.PurchaseRequestDO;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.PurchaseRequestItemDO;
import com.enterprise.procurement.request.infrastructure.persistence.mapper.PurchaseRequestItemMapper;
import com.enterprise.procurement.request.infrastructure.persistence.mapper.PurchaseRequestMapper;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RequestPersistenceConflictTests {
    @Test
    void replaceThrowsConflictAndDoesNotTouchItemsWhenVersionStale() {
        PurchaseRequestMapper requests = mock(PurchaseRequestMapper.class);
        PurchaseRequestItemMapper items = mock(PurchaseRequestItemMapper.class);
        RequestNumberGenerator numbers = mock(RequestNumberGenerator.class);
        RequestPersistence persistence = new RequestPersistence(requests, items, numbers);

        PurchaseRequestDO header = new PurchaseRequestDO();
        header.setId(10L);
        header.setApplicantId(2001L);
        header.setReason("原原因");
        header.setStatus("DRAFT");
        header.setVersion(0);
        PurchaseRequestItemDO line = new PurchaseRequestItemDO();
        line.setPurchaseRequestId(10L);
        line.setItemName("显示器");
        line.setQuantity(new BigDecimal("2.500"));
        line.setUnit("台");

        when(requests.selectById(10L)).thenReturn(header);
        when(items.selectList(any())).thenReturn(List.of(line));
        when(requests.updateContent(eq(10L), eq(0), eq("DRAFT"), eq("新原因"), any(LocalDateTime.class)))
            .thenReturn(0);

        assertThrows(RequestWriteConflictException.class, () -> persistence.replace(
            10L, "新原因", List.of(new PurchaseRequestItem("键盘", null, BigDecimal.ONE, "台"))));
        verify(items, never()).delete(any());
        verify(items, never()).insert(any(PurchaseRequestItemDO.class));
    }
}
