package com.algoviz.commerce.controller;

import com.algoviz.commerce.service.CommerceRefundService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/payment")
public class PaymentRefundCallbackController {
    private final CommerceRefundService refundService;
    public PaymentRefundCallbackController(CommerceRefundService refundService){this.refundService=refundService;}
    @PostMapping("/refund-callback")
    public ResponseEntity<Map<String,String>> callback(@RequestBody String json,@RequestHeader Map<String,String> headers){
        try{refundService.handleRefundCallback(json,headers);return ResponseEntity.ok(Map.of("code","SUCCESS","message","成功"));}
        catch(Exception e){return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("code","FAIL","message","失败"));}
    }
}
