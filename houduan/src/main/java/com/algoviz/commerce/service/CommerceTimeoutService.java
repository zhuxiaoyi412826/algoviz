package com.algoviz.commerce.service;

import com.algoviz.commerce.entity.CommerceOrder;
import com.algoviz.commerce.mapper.CommerceOrderMapper;
import com.algoviz.commerce.mapper.MarketingMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Map;

@Service
public class CommerceTimeoutService {
    private static final Logger log=LoggerFactory.getLogger(CommerceTimeoutService.class);
    private final CommerceOrderMapper orderMapper;
    private final MarketingMapper marketingMapper;
    private final CommerceRefundService refundService;

    public CommerceTimeoutService(CommerceOrderMapper orderMapper,MarketingMapper marketingMapper,
                                  CommerceRefundService refundService) {
        this.orderMapper=orderMapper;this.marketingMapper=marketingMapper;this.refundService=refundService;
    }

    @Scheduled(fixedDelay=60000,initialDelay=30000)
    public void closeExpiredOrders() {
        for(CommerceOrder order:orderMapper.findExpiredPending()) {
            try {
                refundService.closePendingOrder(order.getOrderId());
            } catch(Exception e) {
                log.error("关闭超时订单失败 orderId={}, message={}",order.getOrderId(),e.getMessage());
            }
        }
    }

    @Scheduled(fixedDelay=60000,initialDelay=45000)
    public void refundExpiredGroups() {
        for(Map<String,Object> group:marketingMapper.findExpiredGroups()) {
            Long groupId=((Number)group.get("id")).longValue();
            if("OPEN".equals(group.get("status")) && marketingMapper.markGroupExpired(groupId)==0) continue;
            List<CommerceOrder> orders=orderMapper.findByGroup(groupId);
            for(CommerceOrder order:orders) {
                try {
                    if("PENDING".equals(order.getStatus())) refundService.closePendingOrder(order.getOrderId());
                    else if(List.of("PAID","GROUPING","FULFILLED").contains(order.getStatus())) {
                        refundService.requestRefund(order.getOrderId(),"拼团超时未成团，系统自动全额退款");
                    }
                } catch(Exception e) {
                    log.error("拼团超时退款失败 orderId={}, message={}",order.getOrderId(),e.getMessage());
                }
            }
            List<CommerceOrder> latest=orderMapper.findByGroup(groupId);
            if(!latest.isEmpty() && latest.stream().allMatch(o->List.of("REFUNDED","CLOSED").contains(o.getStatus()))) {
                marketingMapper.markGroupRefunded(groupId);
            }
        }
    }
}
