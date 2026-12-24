package com.algoviz.commerce.service;

import com.algoviz.commerce.entity.CommerceOrder;
import com.algoviz.commerce.entity.MembershipPlan;
import com.algoviz.commerce.entity.MembershipRecord;
import com.algoviz.commerce.mapper.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class PaymentFulfillmentService {
    private final CommerceOrderMapper orderMapper;
    private final MembershipMapper membershipMapper;
    private final EntitlementMapper entitlementMapper;
    private final MarketingMapper marketingMapper;
    private final CoinAccountService coinAccountService;

    public PaymentFulfillmentService(CommerceOrderMapper orderMapper,MembershipMapper membershipMapper,
                                     EntitlementMapper entitlementMapper,MarketingMapper marketingMapper,
                                     CoinAccountService coinAccountService) {
        this.orderMapper=orderMapper; this.membershipMapper=membershipMapper;
        this.entitlementMapper=entitlementMapper; this.marketingMapper=marketingMapper;
        this.coinAccountService=coinAccountService;
    }

    @Transactional
    public void fulfill(String orderId) {
        CommerceOrder order=orderMapper.findByOrderIdForUpdate(orderId);
        if(order==null) throw new IllegalArgumentException("商业订单不存在");
        if("FULFILLED".equals(order.getStatus()) || "REFUNDED".equals(order.getStatus())) return;
        if("CLOSED".equals(order.getStatus())) throw new IllegalStateException("订单已关闭，不能履约");
        if(!List.of("PENDING","PAID","GROUPING").contains(order.getStatus())) {
            throw new IllegalStateException("当前订单状态不支持履约");
        }
        if("PENDING".equals(order.getStatus()) && orderMapper.markPaid(orderId)==0) {
            throw new IllegalStateException("订单支付状态已变化，请重试");
        }
        order=orderMapper.findByOrderId(orderId);
        if(order.getGroupId()!=null) {
            marketingMapper.markMemberPaid(orderId);
            fulfillGroupIfReady(order.getGroupId());
            return;
        }
        fulfillSingle(order);
    }

    private void fulfillGroupIfReady(Long groupId) {
        Map<String,Object> group=marketingMapper.findGroupByIdForUpdate(groupId);
        if(group==null || !"OPEN".equals(group.get("status"))) return;
        List<CommerceOrder> orders=orderMapper.findByGroupForUpdate(groupId);
        int required=((Number)group.get("required_size")).intValue();
        long paid=orders.stream().filter(o->"GROUPING".equals(o.getStatus()) || "FULFILLED".equals(o.getStatus())).count();
        if(orders.size()<required || paid<required) return;
        for(CommerceOrder memberOrder:orders) fulfillSingle(memberOrder);
        marketingMapper.markGroupMembersFulfilled(groupId);
        marketingMapper.markGroupFulfilled(groupId);
    }

    private void fulfillSingle(CommerceOrder order) {
        if("FULFILLED".equals(order.getStatus())) return;
        if(entitlementMapper.countFulfillment(order.getOrderId())==0) {
            if("MEMBERSHIP".equals(order.getItemType())) grantMembership(order);
            else if("COIN_RECHARGE".equals(order.getItemType())) {
                coinAccountService.grant(order.getUserId(),"COIN_RECHARGE",order.getOrderId(),
                        Integer.parseInt(order.getItemId()),"金币充值");
            } else {
                entitlementMapper.grant(order.getUserId(),order.getItemType(),Long.valueOf(order.getItemId()),
                        "ORDER",order.getOrderId());
            }
            if(order.getUserCouponId()!=null) marketingMapper.useCoupon(order.getUserCouponId(),order.getOrderId());
            entitlementMapper.insertFulfillment(order.getOrderId(),order.getUserId(),order.getItemType(),"支付履约完成");
        }
        orderMapper.markFulfilled(order.getOrderId());
    }

    private void grantMembership(CommerceOrder order) {
        MembershipPlan plan=membershipMapper.findPlanById(Long.valueOf(order.getItemId()));
        if(plan==null || plan.getDurationDays()==null || (plan.getDurationDays()!=30 && plan.getDurationDays()!=365)) {
            throw new IllegalStateException("会员套餐无效");
        }
        LocalDateTime latest=membershipMapper.findLatestEnd(order.getUserId());
        LocalDateTime start=latest!=null && latest.isAfter(LocalDateTime.now())?latest:LocalDateTime.now();
        MembershipRecord record=new MembershipRecord();
        record.setUserId(order.getUserId()); record.setPlanId(plan.getId());
        record.setStartsAt(start); record.setEndsAt(start.plusDays(plan.getDurationDays()));
        record.setSourceType("ORDER"); record.setSourceId(order.getOrderId());
        membershipMapper.insertRecord(record);
    }
}
