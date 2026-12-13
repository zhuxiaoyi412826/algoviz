package com.algoviz.commerce.service;

import com.algoviz.commerce.entity.CommerceInvoice;
import com.algoviz.commerce.entity.CommerceOrder;
import com.algoviz.commerce.mapper.InvoiceMapper;
import com.algoviz.common.enums.ErrorCode;
import com.algoviz.common.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InvoiceServiceTest {
    @Mock InvoiceMapper invoiceMapper;
    @Mock CommerceOrderService orderService;
    @InjectMocks InvoiceService service;

    @Test
    void duplicateInvoiceReturnsBusinessConflict() {
        CommerceOrder order=paidOrder();
        when(orderService.ownedOrder(3L,"O1")).thenReturn(order);
        when(invoiceMapper.findByOrderId("O1")).thenReturn(new CommerceInvoice());

        BusinessException error=assertThrows(BusinessException.class,()->apply());

        assertEquals(ErrorCode.CONFLICT.getCode(),error.getCode());
        assertEquals("该订单已申请过发票",error.getMessage());
        verify(invoiceMapper,never()).insert(any());
    }

    @Test
    void concurrentDuplicateInvoiceReturnsBusinessConflict() {
        when(orderService.ownedOrder(3L,"O1")).thenReturn(paidOrder());
        when(invoiceMapper.findByOrderId("O1")).thenReturn(null);
        when(invoiceMapper.insert(any())).thenThrow(new DuplicateKeyException("duplicate order_id"));

        BusinessException error=assertThrows(BusinessException.class,()->apply());

        assertEquals(ErrorCode.CONFLICT.getCode(),error.getCode());
        assertEquals("该订单已申请过发票",error.getMessage());
    }

    private CommerceOrder paidOrder() {
        CommerceOrder order=new CommerceOrder();
        order.setOrderId("O1");order.setUserId(3L);order.setStatus("FULFILLED");
        order.setPaymentMethod("WECHAT");order.setPayAmount(1700);order.setRefundAmount(0);
        return order;
    }

    private CommerceInvoice apply() {
        return service.apply(3L,"O1","验收个人",null,"PERSONAL","test@example.com");
    }
}
