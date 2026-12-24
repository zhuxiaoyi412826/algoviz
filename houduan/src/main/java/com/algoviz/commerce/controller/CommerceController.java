package com.algoviz.commerce.controller;

import com.algoviz.commerce.CommerceSession;
import com.algoviz.commerce.mapper.MembershipMapper;
import com.algoviz.commerce.service.*;
import com.algoviz.service.PaymentService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/commerce")
public class CommerceController {
    private final MembershipMapper membershipMapper;
    private final EntitlementService entitlementService;
    private final CommerceOrderService orderService;
    private final MarketingService marketingService;
    private final CoinAccountService coinService;
    private final InvoiceService invoiceService;
    private final PaymentService paymentService;
    public CommerceController(MembershipMapper membershipMapper,EntitlementService entitlementService,CommerceOrderService orderService,
                              MarketingService marketingService,CoinAccountService coinService,InvoiceService invoiceService,
                              PaymentService paymentService){
        this.membershipMapper=membershipMapper;this.entitlementService=entitlementService;this.orderService=orderService;
        this.marketingService=marketingService;this.coinService=coinService;this.invoiceService=invoiceService;
        this.paymentService=paymentService;
    }
    @GetMapping("/overview") public Map<String,Object> overview(HttpServletRequest request){
        Long userId=CommerceSession.requireUserId(request);Map<String,Object> result=new LinkedHashMap<>();
        result.put("vip",entitlementService.isVip(userId));result.put("membership",entitlementService.activeMembership(userId));
        result.put("membershipRecords",membershipMapper.findUserRecords(userId));result.put("entitlements",entitlementService.userEntitlements(userId));
        result.put("orders",orderService.userOrders(userId));result.put("coins",coinService.account(userId,1,10));return result;
    }
    @PostMapping("/orders/quote") public Object quote(@RequestBody Map<String,Object> body,HttpServletRequest request){
        return orderService.quote(CommerceSession.requireUserId(request),text(body,"itemType"),text(body,"itemId"),longValue(body.get("userCouponId")),longValue(body.get("groupPromotionId")));
    }
    @PostMapping("/orders") public Object create(@RequestBody Map<String,Object> body,HttpServletRequest request){
        return orderService.createOrder(CommerceSession.requireUserId(request),text(body,"itemType"),text(body,"itemId"),longValue(body.get("userCouponId")),longValue(body.get("groupPromotionId")),longValue(body.get("groupId")));
    }
    @PostMapping("/orders/coin") public Object coinPurchase(@RequestBody Map<String,Object> body,HttpServletRequest request){
        return orderService.purchaseWithCoins(CommerceSession.requireUserId(request),text(body,"itemType"),text(body,"itemId"));
    }
    @GetMapping("/orders") public Object orders(HttpServletRequest request){return orderService.userOrders(CommerceSession.requireUserId(request));}
    @GetMapping("/orders/{orderId}") public Object order(@PathVariable String orderId,HttpServletRequest request){return orderService.ownedOrder(CommerceSession.requireUserId(request),orderId);}
    @GetMapping("/coupons") public Object coupons(HttpServletRequest request){return marketingService.userCoupons(CommerceSession.requireUserId(request));}
    @PostMapping("/coupons/claim") public Object claim(@RequestBody Map<String,Object> body,HttpServletRequest request){return marketingService.claim(CommerceSession.requireUserId(request),text(body,"code"));}
    @GetMapping("/coins") public Object coins(@RequestParam(defaultValue="1")int page,@RequestParam(defaultValue="20")int size,HttpServletRequest request){
        Map<String,Object> result=coinService.account(CommerceSession.requireUserId(request),page,size);
        result.put("coinRechargeMockEnabled",paymentService.isCoinRechargeMockEnabled());
        return result;
    }
    @PostMapping("/coins/tip") public Object tip(@RequestBody Map<String,Object> body,HttpServletRequest request){
        return coinService.tip(CommerceSession.requireUserId(request),longValue(body.get("solutionId")),((Number)body.get("amount")).intValue(),text(body,"requestId"));
    }
    @GetMapping("/invoices") public Object invoices(HttpServletRequest request){return invoiceService.userInvoices(CommerceSession.requireUserId(request));}
    @PostMapping("/invoices") public Object invoice(@RequestBody Map<String,Object> body,HttpServletRequest request){
        return invoiceService.apply(CommerceSession.requireUserId(request),text(body,"orderId"),text(body,"title"),text(body,"taxNo"),text(body,"type"),text(body,"email"));
    }
    private static String text(Map<String,Object> body,String key){Object value=body.get(key);return value==null?null:String.valueOf(value);}
    private static Long longValue(Object value){return value==null||String.valueOf(value).isBlank()?null:((Number)value).longValue();}
}
