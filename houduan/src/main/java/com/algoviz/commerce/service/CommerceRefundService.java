package com.algoviz.commerce.service;

import com.algoviz.commerce.entity.CommerceOrder;
import com.algoviz.commerce.mapper.*;
import com.algoviz.common.enums.ErrorCode;
import com.algoviz.common.exception.BusinessException;
import com.algoviz.entity.Order;
import com.algoviz.mapper.OrderMapper;
import com.algoviz.service.PaymentService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Map;

@Service
public class CommerceRefundService {
    private final CommerceOrderMapper commerceOrderMapper;
    private final OrderMapper legacyOrderMapper;
    private final EntitlementMapper entitlementMapper;
    private final MembershipMapper membershipMapper;
    private final MarketingMapper marketingMapper;
    private final InvoiceMapper invoiceMapper;
    private final PaymentService paymentService;
    private final ObjectMapper objectMapper;
    @Value("${algoviz.commerce.mock-payment-enabled:false}")
    private boolean mockPaymentEnabled;

    public CommerceRefundService(CommerceOrderMapper commerceOrderMapper,OrderMapper legacyOrderMapper,
                                 EntitlementMapper entitlementMapper,MembershipMapper membershipMapper,
                                 MarketingMapper marketingMapper,InvoiceMapper invoiceMapper,
                                 PaymentService paymentService,ObjectMapper objectMapper){
        this.commerceOrderMapper=commerceOrderMapper;this.legacyOrderMapper=legacyOrderMapper;
        this.entitlementMapper=entitlementMapper;this.membershipMapper=membershipMapper;
        this.marketingMapper=marketingMapper;this.invoiceMapper=invoiceMapper;
        this.paymentService=paymentService;this.objectMapper=objectMapper;
    }

    @Transactional
    public String requestRefund(String orderId,String reason) {
        Order legacy=legacyOrderMapper.getOrderByIdForUpdate(orderId);
        CommerceOrder order=commerceOrderMapper.findByOrderIdForUpdate(orderId);
        if(order==null || legacy==null) throw new IllegalArgumentException("订单不存在");
        if("REFUNDED".equals(order.getStatus()) || "REFUNDED".equals(legacy.getRefundStatus())) return "REFUNDED";
        if("PROCESSING".equals(legacy.getRefundStatus())) return "PROCESSING";
        if("COIN_RECHARGE".equals(order.getItemType())) throw new BusinessException(ErrorCode.BAD_REQUEST,"金币充值订单不支持退款");
        if(!List.of("PAID","GROUPING","FULFILLED").contains(order.getStatus())) throw new IllegalStateException("当前订单状态不可退款");
        if(!"WECHAT".equals(order.getPaymentMethod()) || order.getPayAmount()<=0) throw new IllegalStateException("仅人民币支付订单可退款");
        if(!"SUCCESS".equals(legacy.getStatus())) throw new IllegalStateException("订单尚未支付成功");
        String refundNo="RFD"+orderId;
        legacyOrderMapper.updateRefundStatus(orderId,"PROCESSING",reason);
        String refundId=paymentService.refundOrder(orderId,refundNo,order.getPayAmount(),order.getPayAmount(),reason);
        if(mockPaymentEnabled) completeRefund(orderId);
        return refundId;
    }

    @Transactional
    public void closePendingOrder(String orderId) {
        Order legacy=legacyOrderMapper.getOrderByIdForUpdate(orderId);
        CommerceOrder order=commerceOrderMapper.findByOrderIdForUpdate(orderId);
        if(order==null || !"PENDING".equals(order.getStatus())) return;
        if(legacy==null) throw new IllegalStateException("支付订单不存在");
        if(!"PENDING".equals(legacy.getStatus())) return;
        if(legacyOrderMapper.closePendingOrder(orderId)==0 || commerceOrderMapper.close(orderId)==0) return;
        marketingMapper.releaseCoupon(orderId);
        marketingMapper.markMemberClosed(orderId);
    }

    @Transactional
    public void completeRefund(String orderId) {
        Order legacy=legacyOrderMapper.getOrderByIdForUpdate(orderId);
        CommerceOrder order=commerceOrderMapper.findByOrderIdForUpdate(orderId);
        if(legacy==null) throw new IllegalArgumentException("支付订单不存在");
        if(order==null || "REFUNDED".equals(order.getStatus())) return;
        if(!List.of("PAID","GROUPING","FULFILLED").contains(order.getStatus())) throw new IllegalStateException("订单状态不支持完成退款");
        if(commerceOrderMapper.markRefunded(orderId)==0) return;
        legacyOrderMapper.completeRefund(orderId);
        entitlementMapper.revokeBySource("ORDER",orderId);
        membershipMapper.revokeBySource("ORDER",orderId);
        invoiceMapper.cancelByOrder(orderId);
        marketingMapper.markMemberRefunded(orderId);
        if(order.getGroupId()!=null) {
            List<CommerceOrder> members=commerceOrderMapper.findByGroupForUpdate(order.getGroupId());
            boolean allClosed=members.stream().allMatch(o->List.of("REFUNDED","CLOSED").contains(o.getStatus()));
            if(allClosed) marketingMapper.markGroupRefunded(order.getGroupId());
        }
    }

    public void handleRefundCallback(String json,Map<String,String> headers) {
        try {
            JsonNode data=objectMapper.readTree(paymentService.decryptCallback(json,headers));
            String orderId=data.path("out_trade_no").asText();
            String status=data.path("refund_status").asText();
            if("SUCCESS".equals(status)) {
                CommerceOrder order=commerceOrderMapper.findByOrderId(orderId);
                if(order==null) throw new IllegalArgumentException("退款订单不存在");
                int refundAmount=data.path("amount").path("refund").asInt(-1);
                if(refundAmount>=0 && refundAmount!=order.getPayAmount()) throw new IllegalArgumentException("退款金额与订单不一致");
                completeRefund(orderId);
            } else if("ABNORMAL".equals(status) || "CLOSED".equals(status)) {
                legacyOrderMapper.updateRefundStatus(orderId,status,"微信退款"+status);
            }
        } catch(Exception e) {
            throw new IllegalStateException("退款回调处理失败："+e.getMessage(),e);
        }
    }
}
