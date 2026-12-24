package com.algoviz.commerce.service;

import com.algoviz.commerce.entity.CommerceOrder;
import com.algoviz.commerce.entity.MembershipPlan;
import com.algoviz.commerce.mapper.CommerceOrderMapper;
import com.algoviz.commerce.mapper.MarketingMapper;
import com.algoviz.commerce.mapper.MembershipMapper;
import com.algoviz.common.enums.ErrorCode;
import com.algoviz.common.exception.BusinessException;
import com.algoviz.common.util.WechatPayUtil;
import com.algoviz.entity.OJProblem;
import com.algoviz.entity.Order;
import com.algoviz.mapper.LearningPathMapper;
import com.algoviz.mapper.OJProblemMapper;
import com.algoviz.mapper.OrderMapper;
import com.algoviz.service.PaymentService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class CommerceOrderService {
    private final CommerceOrderMapper commerceOrderMapper;
    private final OrderMapper legacyOrderMapper;
    private final MembershipMapper membershipMapper;
    private final MarketingMapper marketingMapper;
    private final OJProblemMapper problemMapper;
    private final LearningPathMapper pathMapper;
    private final EntitlementService entitlementService;
    private final PaymentService paymentService;
    private final CoinAccountService coinAccountService;
    private final PaymentFulfillmentService fulfillmentService;

    public CommerceOrderService(CommerceOrderMapper commerceOrderMapper,OrderMapper legacyOrderMapper,
                                MembershipMapper membershipMapper,MarketingMapper marketingMapper,
                                OJProblemMapper problemMapper,LearningPathMapper pathMapper,
                                EntitlementService entitlementService,PaymentService paymentService,
                                CoinAccountService coinAccountService,PaymentFulfillmentService fulfillmentService) {
        this.commerceOrderMapper=commerceOrderMapper; this.legacyOrderMapper=legacyOrderMapper;
        this.membershipMapper=membershipMapper; this.marketingMapper=marketingMapper;
        this.problemMapper=problemMapper; this.pathMapper=pathMapper; this.entitlementService=entitlementService;
        this.paymentService=paymentService; this.coinAccountService=coinAccountService; this.fulfillmentService=fulfillmentService;
    }

    public Map<String,Object> quote(Long userId,String itemType,String itemId,Long userCouponId,Long groupPromotionId) {
        Pricing pricing=price(userId,itemType,itemId,userCouponId,groupPromotionId);
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("itemType",pricing.itemType); result.put("itemId",pricing.itemId); result.put("itemName",pricing.itemName);
        result.put("originalAmount",pricing.original); result.put("promotionAmount",pricing.promotionDiscount);
        result.put("couponAmount",pricing.couponDiscount); result.put("payAmount",pricing.payable);
        result.put("coinAmount",pricing.coinPrice); result.put("promotion",pricing.promotion);
        result.put("group",pricing.groupPromotion); result.put("vip",entitlementService.isVip(userId));
        return result;
    }

    @Transactional
    public Map<String,Object> createOrder(Long userId,String itemType,String itemId,Long userCouponId,
                                          Long groupPromotionId,Long groupId) {
        Pricing pricing=price(userId,itemType,itemId,userCouponId,groupPromotionId);
        if(pricing.original<=0) throw new IllegalStateException("该内容未设置人民币价格");
        if(pricing.payable<=0) throw new IllegalStateException("优惠后金额必须大于0");
        if(groupPromotionId!=null && pricing.groupPromotion==null) throw new IllegalArgumentException("拼团活动不存在或已结束");
        CommerceOrder order=new CommerceOrder();
        order.setOrderId(newOrderId()); order.setUserId(userId); order.setItemType(pricing.itemType); order.setItemId(pricing.itemId);
        order.setItemName(pricing.itemName); order.setOriginalAmount(pricing.original);
        order.setPromotionAmount(pricing.promotionDiscount); order.setCouponAmount(pricing.couponDiscount);
        order.setPayAmount(pricing.payable); order.setCoinAmount(0); order.setPaymentMethod("WECHAT"); order.setStatus("PENDING");
        if(pricing.promotion!=null) order.setPromotionId(number(pricing.promotion.get("id")).longValue());
        if(pricing.groupPromotion!=null) {
            order.setPromotionId(groupPromotionId);
            Map<String,Object> group=prepareGroup(userId,groupId,groupPromotionId,pricing.itemType,pricing.itemId,pricing.groupPromotion,order.getOrderId());
            order.setGroupId(((Number)group.get("id")).longValue());
            order.setExpiresAt((LocalDateTime)group.get("expires_at"));
        } else order.setExpiresAt(LocalDateTime.now().plusMinutes(30));
        if(pricing.userCoupon!=null) order.setUserCouponId(userCouponId);
        insertLegacyOrder(order);
        commerceOrderMapper.insert(order);
        if(userCouponId!=null && marketingMapper.lockCoupon(userCouponId,userId,order.getOrderId())==0) {
            throw new IllegalStateException("优惠券不可用或已被其他订单锁定");
        }
        String qrCode=paymentService.createPaymentCode(order.getOrderId(),order.getItemName(),order.getPayAmount());
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("order",commerceOrderMapper.findByOrderId(order.getOrderId())); result.put("qrCodeText",qrCode);
        result.put("mockPaymentEnabled",paymentService.isMockPaymentEnabled()
                || ("COIN_RECHARGE".equals(order.getItemType()) && paymentService.isCoinRechargeMockEnabled()));
        result.put("group",order.getGroupId()==null?null:marketingMapper.findGroupDetail(order.getGroupId()));
        return result;
    }

    @Transactional
    public Map<String,Object> purchaseWithCoins(Long userId,String itemType,String itemId) {
        Pricing pricing=price(userId,itemType,itemId,null,null);
        if(pricing.coinPrice<=0) throw new IllegalStateException("该内容不支持金币购买");
        CommerceOrder order=new CommerceOrder(); order.setOrderId(newOrderId()); order.setUserId(userId);
        order.setItemType(pricing.itemType); order.setItemId(pricing.itemId); order.setItemName(pricing.itemName);
        order.setOriginalAmount(pricing.original); order.setPromotionAmount(0); order.setCouponAmount(0);
        order.setPayAmount(0); order.setCoinAmount(pricing.coinPrice); order.setPaymentMethod("COIN");
        order.setStatus("PENDING"); order.setExpiresAt(LocalDateTime.now().plusMinutes(5));
        insertLegacyOrder(order); commerceOrderMapper.insert(order);
        coinAccountService.deduct(userId,"COIN_PURCHASE",order.getOrderId(),pricing.coinPrice,"购买"+order.getItemName());
        legacyOrderMapper.updateOrderPaymentInfo(order.getOrderId(),"COIN","COIN-"+order.getOrderId());
        fulfillmentService.fulfill(order.getOrderId());
        Map<String,Object> result=new LinkedHashMap<>(); result.put("order",commerceOrderMapper.findByOrderId(order.getOrderId()));
        result.put("coins",coinAccountService.account(userId,1,1).get("coins")); return result;
    }

    private Pricing price(Long userId,String itemType,String itemId,Long userCouponId,Long groupPromotionId) {
        if(userId==null) throw new IllegalStateException("请先登录");
        Pricing p=new Pricing(); p.itemType=normalizeItemType(itemType); p.itemId=itemId==null?"":itemId.trim();
        if("MEMBERSHIP".equals(p.itemType)) {
            MembershipPlan plan=membershipMapper.findPlanById(parseId(p.itemId));
            if(plan==null || !"ACTIVE".equals(plan.getStatus())) throw new IllegalArgumentException("会员套餐不存在或已下线");
            if(plan.getDurationDays()!=30 && plan.getDurationDays()!=365) throw new IllegalStateException("仅支持30天月会员和365天年会员");
            p.itemName=plan.getName(); p.original=defaultInt(plan.getPriceCash()); p.coinPrice=defaultInt(plan.getPriceCoin());
        } else if("PROBLEM".equals(p.itemType)) {
            OJProblem problem=problemMapper.getProblemById(parseId(p.itemId));
            if(problem==null || !"ACTIVE".equals(problem.getStatus())) throw new IllegalArgumentException("题目不存在或已下线");
            if(entitlementService.hasProblemAccess(userId,problem.getId())) throw new IllegalStateException("你已拥有该题访问权益，无需重复购买");
            p.itemName=problem.getTitle(); p.original=defaultInt(problem.getPriceCash()); p.coinPrice=defaultInt(problem.getPriceCoin());
        } else if("PATH".equals(p.itemType)) {
            Map<String,Object> path=pathMapper.findPublishedPath(parseId(p.itemId));
            if(path==null) throw new IllegalArgumentException("题单不存在或已下线");
            if(entitlementService.hasPathAccess(userId,parseId(p.itemId))) throw new IllegalStateException("你已拥有该题单访问权益，无需重复购买");
            p.itemName=Objects.toString(path.get("title"),"题单"); p.original=intValue(path.get("priceCash")); p.coinPrice=intValue(path.get("priceCoin"));
        } else if("COIN_RECHARGE".equals(p.itemType)) {
            if(!paymentService.isCoinRechargeMockEnabled()) throw new BusinessException(ErrorCode.BAD_REQUEST,"金币模拟充值未开启");
            int amount=parseCoinRechargeAmount(p.itemId);
            p.itemName=amount+" 金币充值"; p.original=amount; p.coinPrice=0;
        } else throw new IllegalArgumentException("不支持的购买类型");
        p.payable=p.original;
        if("COIN_RECHARGE".equals(p.itemType)) {
            if(userCouponId!=null || groupPromotionId!=null) throw new BusinessException(ErrorCode.BAD_REQUEST,"金币充值不支持优惠券或拼团");
            return p;
        }
        if(groupPromotionId!=null) {
            for(Map<String,Object> promotion:marketingMapper.findActivePromotions(p.itemType,p.itemId)) {
                if(Objects.equals(number(promotion.get("id")),groupPromotionId) && "GROUP".equals(promotion.get("promotion_type"))) {
                    validateGroup(promotion); p.groupPromotion=promotion;
                    p.payable=intValue(promotion.get("group_price")); p.promotionDiscount=p.original-p.payable;
                    if(p.payable<=0 || p.promotionDiscount<0) throw new IllegalStateException("拼团价格配置无效");
                    break;
                }
            }
            return p;
        }
        for(Map<String,Object> promotion:marketingMapper.findActivePromotions(p.itemType,p.itemId)) {
            if("GROUP".equals(promotion.get("promotion_type"))) continue;
            int candidate=discount(p.original,promotion);
            if(candidate>=0 && p.original-candidate>p.promotionDiscount) {
                p.promotionDiscount=p.original-candidate; p.payable=candidate; p.promotion=promotion;
            }
        }
        if(userCouponId!=null) {
            Map<String,Object> coupon=marketingMapper.findUserCouponForUpdate(userCouponId);
            validateCoupon(coupon,userId,p.payable);
            p.couponDiscount=discount(p.payable,coupon)==p.payable?0:p.payable-discount(p.payable,coupon);
            p.couponDiscount=Math.min(p.payable,p.couponDiscount); p.payable-=p.couponDiscount; p.userCoupon=coupon;
        }
        return p;
    }

    private Map<String,Object> prepareGroup(Long userId,Long groupId,Long promotionId,String itemType,String itemId,
                                            Map<String,Object> promotion,String orderId) {
        if(groupId==null) {
            int size=intValue(promotion.get("group_size")); int hours=Math.max(1,intValue(promotion.get("group_hours")));
            String groupNo="GRP"+UUID.randomUUID().toString().replace("-","").substring(0,20).toUpperCase(Locale.ROOT);
            marketingMapper.insertGroup(groupNo,promotionId,itemType,itemId,size,LocalDateTime.now().plusHours(hours));
            // 按唯一团号读取，避免依赖多参数 INSERT 的生成键映射。
            Map<String,Object> created=marketingMapper.findGroupByNo(groupNo);
            marketingMapper.insertGroupMember(((Number)created.get("id")).longValue(),userId,orderId);
            return created;
        }
        Map<String,Object> group=marketingMapper.findGroupByIdForUpdate(groupId);
        if(group==null || !"OPEN".equals(group.get("status"))) throw new IllegalStateException("拼团不存在或已截止");
        if(!Objects.equals(number(group.get("promotion_id")),promotionId) || !itemType.equals(group.get("item_type")) || !itemId.equals(group.get("item_id"))) {
            throw new IllegalArgumentException("拼团与所购内容不匹配");
        }
        if(((LocalDateTime)group.get("expires_at")).isBefore(LocalDateTime.now())) throw new IllegalStateException("拼团已超时");
        List<Map<String,Object>> members=marketingMapper.findGroupMembers(groupId);
        if(members.size()>=((Number)group.get("required_size")).intValue()) throw new IllegalStateException("该团已满员");
        marketingMapper.insertGroupMember(groupId,userId,orderId);
        return group;
    }

    private void insertLegacyOrder(CommerceOrder source) {
        Order order=new Order(); order.setOrderId(source.getOrderId());
        order.setProductId(source.getItemType()+":"+source.getItemId()); order.setProductName(source.getItemName());
        order.setAmount(source.getPayAmount()); order.setUserId(source.getUserId()); order.setStatus("PENDING");
        order.setCreateTime(LocalDateTime.now()); order.setUpdateTime(LocalDateTime.now()); legacyOrderMapper.insertOrder(order);
    }

    private void validateCoupon(Map<String,Object> coupon,Long userId,int baseAmount) {
        if(coupon==null || !Objects.equals(number(coupon.get("user_id")),userId) || !"AVAILABLE".equals(coupon.get("status"))) throw new IllegalStateException("优惠券不可用");
        if(!"ACTIVE".equals(coupon.get("couponStatus"))) throw new IllegalStateException("优惠券活动已停用");
        LocalDateTime now=LocalDateTime.now();
        if(now.isBefore((LocalDateTime)coupon.get("startsAt")) || !now.isBefore((LocalDateTime)coupon.get("endsAt"))) throw new IllegalStateException("优惠券不在有效期内");
        if(baseAmount<intValue(coupon.get("minAmount"))) throw new IllegalStateException("未达到优惠券使用门槛");
    }

    private void validateGroup(Map<String,Object> promotion) {
        int size=intValue(promotion.get("group_size"));
        if(size<2 || size>5) throw new IllegalStateException("拼团人数必须为2至5人");
        if(intValue(promotion.get("group_price"))<=0) throw new IllegalStateException("拼团价格未配置");
    }

    private int discount(int amount,Map<String,Object> rule) {
        String type=Objects.toString(rule.get("coupon_type"),Objects.toString(rule.get("couponType"),Objects.toString(rule.get("promotion_type"),"DISCOUNT")));
        Object percentValue=rule.containsKey("discount_percent")?rule.get("discount_percent"):rule.get("discountPercent");
        Object fixedValue=rule.containsKey("discount_amount")?rule.get("discount_amount"):rule.get("discountAmount");
        int percent=intValue(percentValue); int fixed=intValue(fixedValue);
        if(percent>0) return Math.max(0,amount*(100-percent)/100);
        if("AMOUNT".equals(type) || fixed>0) return Math.max(0,amount-fixed);
        return amount;
    }

    public CommerceOrder ownedOrder(Long userId,String orderId) {
        CommerceOrder order=commerceOrderMapper.findByOrderId(orderId);
        if(order==null || !Objects.equals(order.getUserId(),userId)) throw new IllegalArgumentException("订单不存在或无权访问");
        return order;
    }

    public List<CommerceOrder> userOrders(Long userId) { return commerceOrderMapper.findByUserId(userId); }
    private String normalizeItemType(String value) { return value==null?"":value.trim().toUpperCase(Locale.ROOT); }
    private int parseCoinRechargeAmount(String value) {
        final int amount;
        try { amount=Integer.parseInt(value); }
        catch(NumberFormatException e) { throw new BusinessException(ErrorCode.BAD_REQUEST,"充值金币数量必须为1至100000的整数"); }
        if(amount<1 || amount>100000) throw new BusinessException(ErrorCode.BAD_REQUEST,"充值金币数量必须为1至100000的整数");
        return amount;
    }
    private long parseId(String value) { try{return Long.parseLong(value);}catch(Exception e){throw new IllegalArgumentException("内容ID不正确");} }
    private String newOrderId() { return "ALG"+System.currentTimeMillis()+UUID.randomUUID().toString().replace("-","").substring(0,8).toUpperCase(Locale.ROOT); }
    private static int defaultInt(Integer value) { return value==null?0:value; }
    private static int intValue(Object value) { return value==null?0:((Number)value).intValue(); }
    private static Number number(Object value) { return value==null?null:(Number)value; }
    private static class Pricing {
        String itemType,itemId,itemName; int original,promotionDiscount,couponDiscount,payable,coinPrice;
        Map<String,Object> promotion,groupPromotion,userCoupon;
    }
}
