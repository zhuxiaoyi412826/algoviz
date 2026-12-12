package com.algoviz.controller;

import com.algoviz.dto.CreateOrderRequest;
import com.algoviz.dto.CreateOrderResponse;
import com.algoviz.dto.QueryOrderResponse;
import com.algoviz.entity.Product;
import com.algoviz.entity.Order;
import com.algoviz.mapper.OrderMapper;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import com.algoviz.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletRequest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/payment")
@Tag(name = "支付接口(前端)", description = "前端微信支付接口")
public class PaymentController {
    
    private static final Logger logger = LoggerFactory.getLogger(PaymentController.class);
    
    @Autowired
    private PaymentService paymentService;

    @Autowired
    private OrderMapper orderMapper;
    
    /**
     * 获取商品列表
     */
    @GetMapping("/products")
    @Operation(summary = "获取商品列表", description = "获取所有可购买的商品列表")
    public Map<String, Object> getProducts() {
        logger.info("获取商品列表");
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("products", paymentService.getProductList());
        return result;
    }
    
    /**
     * 获取商品详情
     */
    @GetMapping("/products/{productId}")
    @Operation(summary = "获取商品详情", description = "根据商品ID获取商品详情")
    public Map<String, Object> getProduct(@PathVariable String productId) {
        logger.info("获取商品详情：{}", productId);
        Map<String, Object> result = new HashMap<>();
        Product product = paymentService.getProduct(productId);
        
        if (product != null) {
            result.put("success", true);
            result.put("product", product);
        } else {
            result.put("success", false);
            result.put("message", "商品不存在");
        }
        
        return result;
    }
    
    /**
     * 创建支付订单
     */
    @PostMapping("/order")
    @Operation(summary = "创建订单", description = "创建微信支付订单")
    public CreateOrderResponse createOrder(@RequestBody CreateOrderRequest request, HttpServletRequest httpRequest) {
        logger.info("创建订单，商品ID：{}", request.getProductId());

        Long userId = getCurrentUserId(httpRequest);
        if (userId == null) return CreateOrderResponse.fail("请先登录后再创建订单");
        return paymentService.createOrder(request.getProductId(), userId);
    }

    /**
     * 从 Session / Cookie 读取当前前台用户 ID（与 CoinController 同口径）
     */
    private Long getCurrentUserId(HttpServletRequest request) {
        jakarta.servlet.http.HttpSession session = request.getSession(false);
        if (session != null) {
            Object obj = session.getAttribute(com.algoviz.config.AuthInterceptor.SESSION_USER);
            if (obj instanceof com.algoviz.entity.User) {
                com.algoviz.entity.User user = (com.algoviz.entity.User) obj;
                if (user.getId() != null) return user.getId().longValue();
            }
        }
        return null;
    }
    
    /**
     * 查询订单状态
     */
    @GetMapping("/order/{orderId}")
    @Operation(summary = "查询订单", description = "查询支付订单状态")
    public QueryOrderResponse queryOrder(@PathVariable String orderId, HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        Order order = orderMapper.getOrderById(orderId);
        if (userId == null || order == null || !userId.equals(order.getUserId())) {
            return QueryOrderResponse.fail("订单不存在或无权访问");
        }
        return paymentService.queryOrder(orderId);
    }
    
    /**
     * 模拟支付（用于测试）
     */
    @PostMapping("/order/{orderId}/mock-pay")
    @Operation(summary = "模拟支付", description = "模拟微信支付成功（测试用）")
    public Map<String, Object> mockPayment(@PathVariable String orderId, HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        Order order = orderMapper.getOrderById(orderId);
        if (userId == null || order == null || !userId.equals(order.getUserId())) {
            throw new IllegalArgumentException("订单不存在或无权访问");
        }
        paymentService.mockPayment(orderId);
        
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("message", "模拟支付成功");
        return result;
    }
    
    /**
     * 支付回调接口
     */
    @PostMapping("/callback")
    @Operation(summary = "支付回调", description = "微信支付回调通知接口")
    public ResponseEntity<Map<String, Object>> paymentCallback(@RequestBody(required = false) String jsonData,
                                               @RequestHeader Map<String, String> headers) {
        try {
            if (jsonData == null || jsonData.isEmpty()) throw new IllegalArgumentException("回调请求体为空");
            paymentService.handlePaymentCallback(jsonData, headers);
            Map<String, Object> result = new HashMap<>();
            result.put("code", "SUCCESS");
            result.put("message", "成功");
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            logger.error("支付回调处理失败：{}", e.getMessage());
            Map<String, Object> result = new HashMap<>();
            result.put("code", "FAIL");
            result.put("message", "失败");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(result);
        }
    }
}
