package com.algoviz.commerce.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.algoviz.commerce.entity.MembershipPlan;
import com.algoviz.commerce.service.*;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.Map;

@SaCheckLogin
@RestController
@RequestMapping("/api/admin/commerce")
public class AdminCommerceController {
    private final CommerceAdminService adminService;
    private final CommerceRefundService refundService;
    private final CommerceReconcileService reconcileService;
    public AdminCommerceController(CommerceAdminService adminService,CommerceRefundService refundService,CommerceReconcileService reconcileService){
        this.adminService=adminService;this.refundService=refundService;this.reconcileService=reconcileService;
    }
    @GetMapping("/plans") public Object plans(){return adminService.plans();}
    @PostMapping("/plans") public Object createPlan(@RequestBody MembershipPlan plan){return adminService.savePlan(plan,true);}
    @PutMapping("/plans/{id}") public Object updatePlan(@PathVariable Long id,@RequestBody MembershipPlan plan){plan.setId(id);return adminService.savePlan(plan,false);}
    @GetMapping("/coupons") public Object coupons(){return adminService.coupons();}
    @PostMapping("/coupons") public Object createCoupon(@RequestBody Map<String,Object> data){return adminService.saveCoupon(data,true);}
    @PutMapping("/coupons/{id}") public Object updateCoupon(@PathVariable Long id,@RequestBody Map<String,Object> data){data.put("id",id);return adminService.saveCoupon(data,false);}
    @GetMapping("/promotions") public Object promotions(){return adminService.promotions();}
    @PostMapping("/promotions") public Object createPromotion(@RequestBody Map<String,Object> data){return adminService.savePromotion(data,true);}
    @PutMapping("/promotions/{id}") public Object updatePromotion(@PathVariable Long id,@RequestBody Map<String,Object> data){data.put("id",id);return adminService.savePromotion(data,false);}
    @GetMapping("/groups") public Object groups(){return adminService.groups();}
    @GetMapping("/groups/{id}/members") public Object groupMembers(@PathVariable Long id){return adminService.groupMembers(id);}
    @GetMapping("/orders") public Object orders(@RequestParam(defaultValue="1")int page,@RequestParam(defaultValue="50")int size){return adminService.orders(page,size);}
    @PostMapping("/orders/{orderId}/refund") public Object refund(@PathVariable String orderId,@RequestBody(required=false)Map<String,Object> data){
        String reason=data==null?null:String.valueOf(data.getOrDefault("reason","管理员全额退款"));return Map.of("refundId",refundService.requestRefund(orderId,reason));
    }
    @GetMapping("/invoices") public Object invoices(){return adminService.invoices();}
    @PutMapping("/invoices/{id}") public Object invoice(@PathVariable Long id,@RequestBody Map<String,Object> data){
        return adminService.handleInvoice(id,String.valueOf(data.get("status")),data.get("fileUrl")==null?null:String.valueOf(data.get("fileUrl")),data.get("rejectReason")==null?null:String.valueOf(data.get("rejectReason")));
    }
    @GetMapping("/reconcile") public Object reconcile(@RequestParam String start,@RequestParam String end){return reconcileService.report(LocalDate.parse(start),LocalDate.parse(end));}
    @GetMapping("/reconcile/export") public ResponseEntity<byte[]> export(@RequestParam String start,@RequestParam String end){
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=commerce-reconcile-"+start+"-"+end+".csv")
                .contentType(new MediaType("text","csv",java.nio.charset.StandardCharsets.UTF_8)).body(reconcileService.csv(LocalDate.parse(start),LocalDate.parse(end)));
    }
}
