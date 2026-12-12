package com.algoviz.commerce.service;

import com.algoviz.commerce.entity.CommerceInvoice;
import com.algoviz.commerce.entity.MembershipPlan;
import com.algoviz.commerce.mapper.*;
import com.algoviz.common.enums.ErrorCode;
import com.algoviz.common.exception.BusinessException;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class CommerceAdminService {
    private final MembershipMapper membershipMapper;
    private final MarketingMapper marketingMapper;
    private final CommerceOrderMapper orderMapper;
    private final InvoiceMapper invoiceMapper;
    public CommerceAdminService(MembershipMapper membershipMapper,MarketingMapper marketingMapper,
                                CommerceOrderMapper orderMapper,InvoiceMapper invoiceMapper){
        this.membershipMapper=membershipMapper;this.marketingMapper=marketingMapper;this.orderMapper=orderMapper;this.invoiceMapper=invoiceMapper;
    }
    public List<MembershipPlan> plans(){return membershipMapper.findAllPlans();}
    public MembershipPlan savePlan(MembershipPlan plan,boolean create){
        if(plan==null) throw new IllegalArgumentException("套餐参数不能为空");
        plan.setName(requiredText(plan.getName(),"套餐名称",100));
        if(plan.getDurationDays()==null || (plan.getDurationDays()!=30 && plan.getDurationDays()!=365)) throw new IllegalArgumentException("套餐时长仅支持30或365天");
        if(plan.getPriceCash()==null || plan.getPriceCash()<0 || plan.getPriceCoin()==null || plan.getPriceCoin()<0) throw new IllegalArgumentException("价格不能为负数");
        plan.setStatus(normalizeStatus(plan.getStatus()));
        if(create){
            String code=plan.getCode()==null?"":plan.getCode().trim().toUpperCase(Locale.ROOT);
            if(!code.matches("[A-Z0-9_]{1,32}")) throw new IllegalArgumentException("套餐编码仅支持1至32位字母、数字和下划线");
            plan.setCode(code);
            membershipMapper.insertPlan(plan);
        }else membershipMapper.updatePlan(plan);
        return membershipMapper.findPlanById(plan.getId());
    }
    public List<Map<String,Object>> coupons(){return marketingMapper.findAllCoupons();}
    public Map<String,Object> saveCoupon(Map<String,Object> coupon,boolean create){
        String code=upper(coupon.get("code"));
        if(!code.matches("[A-Z0-9_-]{1,40}")) throw new IllegalArgumentException("券码仅支持1至40位字母、数字、下划线和短横线");
        coupon.put("code",code);
        coupon.put("name",requiredText(coupon.get("name"),"优惠券名称",100));
        String type=upper(coupon.getOrDefault("couponType","AMOUNT"));
        if(!List.of("AMOUNT","PERCENT").contains(type)) throw new IllegalArgumentException("优惠券类型不正确");
        coupon.put("couponType",type);
        int amount=intValue(coupon.get("discountAmount"),"优惠金额");
        int percent=intValue(coupon.get("discountPercent"),"减免比例");
        int minAmount=intValue(coupon.get("minAmount"),"使用门槛");
        int totalCount=intValue(coupon.get("totalCount"),"发放总数量");
        int perUserLimit=coupon.get("perUserLimit")==null?1:intValue(coupon.get("perUserLimit"),"每人限领数量");
        if("AMOUNT".equals(type)){
            if(amount<=0) throw new IllegalArgumentException("金额券的优惠金额必须大于0");
            percent=0;
        }else{
            if(percent<=0 || percent>=100) throw new IllegalArgumentException("折扣券的减免比例必须为1至99");
            amount=0;
        }
        if(minAmount<0 || totalCount<0) throw new IllegalArgumentException("使用门槛和发放总数量不能为负数");
        if(perUserLimit<1) throw new IllegalArgumentException("每人限领数量必须大于0");
        coupon.put("discountAmount",amount);coupon.put("discountPercent",percent);coupon.put("minAmount",minAmount);
        coupon.put("totalCount",totalCount);coupon.put("perUserLimit",perUserLimit);coupon.put("status",normalizeStatus(coupon.get("status")));
        validatePeriod(coupon);
        if(create){
            if(marketingMapper.findCouponByCode(code)!=null)throw new BusinessException(ErrorCode.BAD_REQUEST,"券码已存在");
            marketingMapper.insertCoupon(coupon);
        }else marketingMapper.updateCoupon(coupon);
        return marketingMapper.findCouponByCode(code);
    }
    public List<Map<String,Object>> promotions(){return marketingMapper.findAllPromotions();}
    public List<Map<String,Object>> groups(){return marketingMapper.findAllGroups();}
    public List<Map<String,Object>> groupMembers(Long groupId){return marketingMapper.findGroupMembers(groupId);}
    public Map<String,Object> savePromotion(Map<String,Object> promotion,boolean create){
        promotion.put("name",requiredText(promotion.get("name"),"活动名称",100));
        String type=upper(promotion.getOrDefault("promotionType","DISCOUNT"));
        if(!List.of("DISCOUNT","FLASH","GROUP").contains(type)) throw new IllegalArgumentException("促销类型不正确");
        String itemType=upper(promotion.getOrDefault("itemType","ALL"));
        if(!List.of("ALL","MEMBERSHIP","PROBLEM","PATH").contains(itemType)) throw new IllegalArgumentException("适用内容类型不正确");
        String itemId="ALL".equals(itemType)?"ALL":upper(promotion.getOrDefault("itemId","ALL"));
        if(itemId.isBlank()) throw new IllegalArgumentException("适用内容ID不能为空");
        if(!"ALL".equals(itemId)){
            try{if(Long.parseLong(itemId)<=0)throw new IllegalArgumentException("适用内容ID必须为正整数");}
            catch(NumberFormatException e){throw new IllegalArgumentException("适用内容ID必须为正整数或ALL");}
        }
        int amount=intValue(promotion.get("discountAmount"),"优惠金额");
        int percent=intValue(promotion.get("discountPercent"),"减免比例");
        int groupPrice=intValue(promotion.get("groupPrice"),"拼团价格");
        int groupSize=intValue(promotion.get("groupSize"),"拼团人数");
        int groupHours=promotion.get("groupHours")==null?24:intValue(promotion.get("groupHours"),"拼团时限");
        if(amount<0 || percent<0 || percent>=100) throw new IllegalArgumentException("优惠金额不能为负数，减免比例必须为0至99");
        if(groupHours<1) throw new IllegalArgumentException("拼团时限必须大于0小时");
        if("GROUP".equals(type)){
            if(groupSize<2 || groupSize>5) throw new IllegalArgumentException("拼团人数必须为2至5人");
            if(groupPrice<=0) throw new IllegalArgumentException("拼团价格必须大于0");
            amount=0;percent=0;
        }else{
            if(amount<=0 && percent<=0) throw new IllegalArgumentException("普通促销必须设置优惠金额或减免比例");
            groupPrice=0;groupSize=0;
        }
        promotion.put("promotionType",type);promotion.put("itemType",itemType);promotion.put("itemId",itemId);
        promotion.put("discountAmount",amount);promotion.put("discountPercent",percent);promotion.put("groupPrice",groupPrice);
        promotion.put("groupSize",groupSize);promotion.put("groupHours",groupHours);promotion.put("priority",intValue(promotion.get("priority"),"优先级"));
        promotion.put("status",normalizeStatus(promotion.get("status")));
        validatePeriod(promotion);
        if(create)marketingMapper.insertPromotion(promotion);else marketingMapper.updatePromotion(promotion);
        return promotion;
    }
    private String requiredText(Object value,String field,int maxLength){
        String text=value==null?"":String.valueOf(value).trim();
        if(text.isEmpty())throw new IllegalArgumentException(field+"不能为空");
        if(text.length()>maxLength)throw new IllegalArgumentException(field+"不能超过"+maxLength+"个字符");
        return text;
    }
    private String upper(Object value){return value==null?"":String.valueOf(value).trim().toUpperCase(Locale.ROOT);}
    private String normalizeStatus(Object value){
        String status=value==null || String.valueOf(value).isBlank()?"ACTIVE":upper(value);
        if(!List.of("ACTIVE","INACTIVE").contains(status))throw new IllegalArgumentException("状态仅支持ACTIVE或INACTIVE");
        return status;
    }
    private int intValue(Object value,String field){
        if(value==null || String.valueOf(value).isBlank())return 0;
        try{return new BigDecimal(String.valueOf(value)).intValueExact();}
        catch(NumberFormatException|ArithmeticException e){throw new IllegalArgumentException(field+"必须为有效整数");}
    }
    private void validatePeriod(Map<String,Object> data){
        LocalDateTime startsAt=dateTime(data.get("startsAt"),"开始时间");
        LocalDateTime endsAt=dateTime(data.get("endsAt"),"结束时间");
        if(!endsAt.isAfter(startsAt))throw new IllegalArgumentException("结束时间必须晚于开始时间");
        data.put("startsAt",startsAt);data.put("endsAt",endsAt);
    }
    private LocalDateTime dateTime(Object value,String field){
        if(value instanceof LocalDateTime time)return time;
        if(value==null || String.valueOf(value).isBlank())throw new IllegalArgumentException(field+"不能为空");
        try{return LocalDateTime.parse(String.valueOf(value).trim().replace(' ','T'));}
        catch(DateTimeParseException e){throw new IllegalArgumentException(field+"格式不正确");}
    }
    public List<com.algoviz.commerce.entity.CommerceOrder> orders(int page,int size){int p=Math.max(1,page),s=Math.max(1,Math.min(size,200));return orderMapper.findAll((p-1)*s,s);}
    public List<CommerceInvoice> invoices(){return invoiceMapper.findAll();}
    public CommerceInvoice handleInvoice(Long id,String status,String fileUrl,String reason){
        if(!List.of("ISSUED","REJECTED").contains(status))throw new IllegalArgumentException("发票处理状态不正确");
        if("REJECTED".equals(status)&&(reason==null||reason.isBlank()))throw new IllegalArgumentException("驳回时必须填写原因");
        if(invoiceMapper.handle(id,status,fileUrl,reason)==0)throw new IllegalStateException("发票不存在或已处理");
        return invoiceMapper.findById(id);
    }
}
