package com.algoviz.commerce.service;

import com.algoviz.commerce.entity.CommerceOrder;
import com.algoviz.commerce.mapper.CommerceOrderMapper;
import com.algoviz.commerce.mapper.MarketingMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.List;
import java.util.Map;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CommerceTimeoutServiceTest {
    @Mock CommerceOrderMapper orderMapper;
    @Mock MarketingMapper marketingMapper;
    @Mock CommerceRefundService refundService;
    @InjectMocks CommerceTimeoutService service;

    @Test
    void expiredGroupClosesPendingOrdersAndRefundsPaidOrders() {
        CommerceOrder pending=order("P1","PENDING");
        CommerceOrder paid=order("G1","GROUPING");
        when(marketingMapper.findExpiredGroups()).thenReturn(List.of(Map.of("id",5L,"status","OPEN")));
        when(marketingMapper.markGroupExpired(5L)).thenReturn(1);
        when(orderMapper.findByGroup(5L)).thenReturn(List.of(pending,paid),
                List.of(order("P1","CLOSED"),order("G1","REFUNDED")));

        service.refundExpiredGroups();

        verify(refundService).closePendingOrder("P1");
        verify(refundService).requestRefund("G1","拼团超时未成团，系统自动全额退款");
        verify(marketingMapper).markGroupRefunded(5L);
    }

    private CommerceOrder order(String id,String status) {
        CommerceOrder order=new CommerceOrder();
        order.setOrderId(id);order.setStatus(status);order.setGroupId(5L);
        return order;
    }
}
