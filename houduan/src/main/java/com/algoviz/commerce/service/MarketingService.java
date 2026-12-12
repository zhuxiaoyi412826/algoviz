package com.algoviz.commerce.service;

import com.algoviz.commerce.mapper.MarketingMapper;
import com.algoviz.common.enums.ErrorCode;
import com.algoviz.common.exception.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class MarketingService {
    private final MarketingMapper marketingMapper;
    public MarketingService(MarketingMapper marketingMapper){this.marketingMapper=marketingMapper;}

    @Transactional
    public Map<String,Object> claim(Long userId,String code) {
        if(code==null || code.isBlank()) throw new BusinessException(ErrorCode.BAD_REQUEST,"请输入优惠券码");
        Map<String,Object> coupon=marketingMapper.findCouponByCode(code.trim().toUpperCase());
        if(coupon==null) throw new BusinessException(ErrorCode.BAD_REQUEST,"优惠券不存在");
        Long id=((Number)coupon.get("id")).longValue();
        coupon=marketingMapper.findCouponByIdForUpdate(id);
        int limit=((Number)coupon.get("per_user_limit")).intValue();
        if(marketingMapper.countUserClaims(id,userId)>=limit) throw new BusinessException(ErrorCode.BAD_REQUEST,"已达到该券领取上限");
        if(marketingMapper.increaseClaim(id)==0) throw new BusinessException(ErrorCode.BAD_REQUEST,"优惠券已领完或不在领取期");
        marketingMapper.insertUserCoupon(id,userId);
        return marketingMapper.findUserCoupons(userId).stream().filter(c->Objects.equals(((Number)c.get("coupon_id")).longValue(),id)).findFirst().orElse(coupon);
    }

    public List<Map<String,Object>> userCoupons(Long userId){return marketingMapper.findUserCoupons(userId);}
    public List<Map<String,Object>> availableCoupons(){return marketingMapper.findAvailableCoupons();}
    public Map<String,Object> group(Long id){return marketingMapper.findGroupDetail(id);}
    public List<Map<String,Object>> groupMembers(Long id){return marketingMapper.findGroupMembers(id);}
}
