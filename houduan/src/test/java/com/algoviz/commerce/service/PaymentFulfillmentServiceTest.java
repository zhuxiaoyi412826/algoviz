package com.algoviz.commerce.service;

import com.algoviz.commerce.entity.CommerceOrder;
import com.algoviz.commerce.entity.MembershipPlan;
import com.algoviz.commerce.entity.MembershipRecord;
import com.algoviz.commerce.mapper.CommerceOrderMapper;
import com.algoviz.commerce.mapper.EntitlementMapper;
import com.algoviz.commerce.mapper.MarketingMapper;
import com.algoviz.commerce.mapper.MembershipMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentFulfillmentServiceTest {
    @Mock CommerceOrderMapper orderMapper;
    @Mock MembershipMapper membershipMapper;
    @Mock EntitlementMapper entitlementMapper;
    @Mock MarketingMapper marketingMapper;
    @Mock CoinAccountService coinAccountService;
    @InjectMocks PaymentFulfillmentService service;

    @Test
    void closedOrderCannotBeFulfilled() {
        CommerceOrder order=order("A1","PENDING",null,"PROBLEM","8");
        order.setStatus("CLOSED");
        when(orderMapper.findByOrderIdForUpdate("A1")).thenReturn(order);

        assertThrows(IllegalStateException.class,()->service.fulfill("A1"));
        verify(entitlementMapper,never()).grant(anyLong(),anyString(),anyLong(),anyString(),anyString());
    }

    @Test
    void membershipRenewalStartsAtCurrentMembershipEnd() {
        CommerceOrder order=order("A2","PENDING",null,"MEMBERSHIP","1");
        MembershipPlan plan=new MembershipPlan();plan.setId(1L);plan.setDurationDays(30);
        LocalDateTime currentEnd=LocalDateTime.now().plusDays(12);
        when(orderMapper.findByOrderIdForUpdate("A2")).thenReturn(order);
        when(orderMapper.markPaid("A2")).thenAnswer(invocation->{order.setStatus("PAID");return 1;});
        when(orderMapper.findByOrderId("A2")).thenReturn(order);
        when(membershipMapper.findPlanById(1L)).thenReturn(plan);
        when(membershipMapper.findLatestEnd(3L)).thenReturn(currentEnd);

        service.fulfill("A2");

        ArgumentCaptor<MembershipRecord> captor=ArgumentCaptor.forClass(MembershipRecord.class);
        verify(membershipMapper).insertRecord(captor.capture());
        assertEquals(currentEnd,captor.getValue().getStartsAt());
        assertEquals(currentEnd.plusDays(30),captor.getValue().getEndsAt());
        assertEquals("A2",captor.getValue().getSourceId());
        verify(entitlementMapper).insertFulfillment("A2",3L,"MEMBERSHIP","支付履约完成");
    }

    @Test
    void groupWaitsUntilEveryRequiredMemberPays() {
        CommerceOrder first=order("G1","GROUPING",5L,"PROBLEM","8");
        CommerceOrder second=order("G2","PENDING",5L,"PROBLEM","8");
        second.setUserId(4L);
        when(orderMapper.findByOrderIdForUpdate("G1")).thenReturn(first);
        when(orderMapper.findByOrderId("G1")).thenReturn(first);
        when(marketingMapper.findGroupByIdForUpdate(5L)).thenReturn(Map.of("status","OPEN","required_size",2));
        when(orderMapper.findByGroupForUpdate(5L)).thenReturn(List.of(first,second));

        service.fulfill("G1");

        verify(entitlementMapper,never()).grant(anyLong(),anyString(),anyLong(),anyString(),anyString());
        verify(marketingMapper,never()).markGroupFulfilled(anyLong());
    }

    @Test
    void paidGroupFulfillsEveryMember() {
        CommerceOrder first=order("G1","GROUPING",5L,"PROBLEM","8");
        CommerceOrder second=order("G2","GROUPING",5L,"PROBLEM","8");second.setUserId(4L);
        when(orderMapper.findByOrderIdForUpdate("G1")).thenReturn(first);
        when(orderMapper.findByOrderId("G1")).thenReturn(first);
        when(marketingMapper.findGroupByIdForUpdate(5L)).thenReturn(Map.of("status","OPEN","required_size",2));
        when(orderMapper.findByGroupForUpdate(5L)).thenReturn(List.of(first,second));

        service.fulfill("G1");

        verify(entitlementMapper).grant(3L,"PROBLEM",8L,"ORDER","G1");
        verify(entitlementMapper).grant(4L,"PROBLEM",8L,"ORDER","G2");
        verify(orderMapper).markFulfilled("G1");verify(orderMapper).markFulfilled("G2");
        verify(marketingMapper).markGroupMembersFulfilled(5L);
        verify(marketingMapper).markGroupFulfilled(5L);
    }

    @Test
    void pathPurchaseGrantsPermanentEntitlement() {
        CommerceOrder order=order("P1","PENDING",null,"PATH","12");
        when(orderMapper.findByOrderIdForUpdate("P1")).thenReturn(order);
        when(orderMapper.markPaid("P1")).thenReturn(1);
        when(orderMapper.findByOrderId("P1")).thenReturn(order);

        service.fulfill("P1");

        verify(entitlementMapper).grant(3L,"PATH",12L,"ORDER","P1");
        verify(entitlementMapper).insertFulfillment("P1",3L,"PATH","支付履约完成");
        verify(orderMapper).markFulfilled("P1");
    }

    @Test
    void coinRechargeCreditsCoinsWithoutGrantingEntitlement() {
        CommerceOrder order=order("R1","PENDING",null,"COIN_RECHARGE","600");
        when(orderMapper.findByOrderIdForUpdate("R1")).thenReturn(order);
        when(orderMapper.markPaid("R1")).thenReturn(1);
        when(orderMapper.findByOrderId("R1")).thenReturn(order);

        service.fulfill("R1");

        verify(coinAccountService).grant(3L,"COIN_RECHARGE","R1",600,"金币充值");
        verify(entitlementMapper,never()).grant(anyLong(),anyString(),anyLong(),anyString(),anyString());
        verify(entitlementMapper).insertFulfillment("R1",3L,"COIN_RECHARGE","支付履约完成");
        verify(orderMapper).markFulfilled("R1");
    }

    private CommerceOrder order(String id,String status,Long groupId,String itemType,String itemId) {
        CommerceOrder order=new CommerceOrder();
        order.setOrderId(id);order.setUserId(3L);order.setStatus(status);order.setGroupId(groupId);
        order.setItemType(itemType);order.setItemId(itemId);order.setItemName("测试内容");
        order.setPayAmount(100);order.setRefundAmount(0);
        return order;
    }
}
