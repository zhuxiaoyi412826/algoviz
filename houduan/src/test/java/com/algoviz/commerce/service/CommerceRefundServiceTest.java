package com.algoviz.commerce.service;

import com.algoviz.commerce.entity.CommerceOrder;
import com.algoviz.commerce.mapper.*;
import com.algoviz.entity.Order;
import com.algoviz.mapper.OrderMapper;
import com.algoviz.service.PaymentService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CommerceRefundServiceTest {
    @Mock CommerceOrderMapper commerceOrderMapper;
    @Mock OrderMapper legacyOrderMapper;
    @Mock EntitlementMapper entitlementMapper;
    @Mock MembershipMapper membershipMapper;
    @Mock MarketingMapper marketingMapper;
    @Mock InvoiceMapper invoiceMapper;
    @Mock PaymentService paymentService;
    CommerceRefundService service;

    @BeforeEach
    void setUp() {
        service=new CommerceRefundService(commerceOrderMapper,legacyOrderMapper,entitlementMapper,membershipMapper,
                marketingMapper,invoiceMapper,paymentService,new ObjectMapper());
    }

    @Test
    void refundRequestUsesStableRefundNumber() {
        CommerceOrder order=order("FULFILLED");Order legacy=legacy();
        when(legacyOrderMapper.getOrderByIdForUpdate("A1")).thenReturn(legacy);
        when(commerceOrderMapper.findByOrderIdForUpdate("A1")).thenReturn(order);
        when(paymentService.refundOrder("A1","RFDA1",100,100,"全额退款")).thenReturn("wx-refund");

        assertEquals("wx-refund",service.requestRefund("A1","全额退款"));
        verify(legacyOrderMapper).updateRefundStatus("A1","PROCESSING","全额退款");
    }

    @Test
    void completedRefundRevokesOrderBenefitsAndInvoice() {
        CommerceOrder order=order("FULFILLED");Order legacy=legacy();legacy.setRefundStatus("PROCESSING");
        when(legacyOrderMapper.getOrderByIdForUpdate("A1")).thenReturn(legacy);
        when(commerceOrderMapper.findByOrderIdForUpdate("A1")).thenReturn(order);
        when(commerceOrderMapper.markRefunded("A1")).thenReturn(1);

        service.completeRefund("A1");

        verify(entitlementMapper).revokeBySource("ORDER","A1");
        verify(membershipMapper).revokeBySource("ORDER","A1");
        verify(invoiceMapper).cancelByOrder("A1");
        verify(legacyOrderMapper).completeRefund("A1");
    }

    @Test
    void closingPendingOrderClosesBothOrderRecordsAndReleasesCoupon() {
        CommerceOrder order=order("PENDING");Order legacy=legacy();legacy.setStatus("PENDING");
        when(legacyOrderMapper.getOrderByIdForUpdate("A1")).thenReturn(legacy);
        when(commerceOrderMapper.findByOrderIdForUpdate("A1")).thenReturn(order);
        when(legacyOrderMapper.closePendingOrder("A1")).thenReturn(1);
        when(commerceOrderMapper.close("A1")).thenReturn(1);

        service.closePendingOrder("A1");

        verify(marketingMapper).releaseCoupon("A1");
        verify(marketingMapper).markMemberClosed("A1");
    }

    private CommerceOrder order(String status) {
        CommerceOrder order=new CommerceOrder();order.setOrderId("A1");order.setUserId(3L);order.setStatus(status);
        order.setPaymentMethod("WECHAT");order.setPayAmount(100);order.setRefundAmount(0);
        return order;
    }

    private Order legacy() {
        Order order=new Order();order.setOrderId("A1");order.setStatus("SUCCESS");order.setAmount(100);
        return order;
    }
}
