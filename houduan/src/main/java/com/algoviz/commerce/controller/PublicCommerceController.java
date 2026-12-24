package com.algoviz.commerce.controller;

import com.algoviz.commerce.service.CoinRuleService;
import com.algoviz.commerce.service.MarketingService;
import com.algoviz.commerce.mapper.MembershipMapper;
import org.springframework.web.bind.annotation.*;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/public/commerce")
public class PublicCommerceController {
    private final MembershipMapper membershipMapper;
    private final MarketingService marketingService;
    private final CoinRuleService coinRuleService;
    public PublicCommerceController(MembershipMapper membershipMapper,MarketingService marketingService,CoinRuleService coinRuleService){
        this.membershipMapper=membershipMapper;this.marketingService=marketingService;this.coinRuleService=coinRuleService;
    }
    @GetMapping("/plans") public Object plans(){return membershipMapper.findActivePlans();}
    @GetMapping("/coupons") public Object coupons(){return marketingService.availableCoupons();}
    @GetMapping("/coin-rules") public Object coinRules(){
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("rules",coinRuleService.rulesText());
        result.put("tipAmounts",coinRuleService.tipAmounts());
        return result;
    }
    @GetMapping("/groups/{id}") public Object group(@PathVariable Long id){
        Map<String,Object> result=new LinkedHashMap<>();result.put("group",marketingService.group(id));result.put("members",marketingService.groupMembers(id));return result;
    }
}
