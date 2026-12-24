package com.algoviz.service;

import com.algoviz.dto.CreateOrderResponse;
import com.algoviz.dto.QueryOrderResponse;
import com.algoviz.entity.Product;

import java.util.List;

public interface PaymentService {
    
    /**
     * 获取商品列表
     */
    List<Product> getProductList();
    
    /**
     * 获取商品信息
     */
    Product getProduct(String productId);
    
    /**
     * 创建支付订单
     */
    CreateOrderResponse createOrder(String productId, Long userId);
    
    /**
     * 查询订单状态
     */
    QueryOrderResponse queryOrder(String orderId);
    
    /** 为已创建的订单获取真实微信支付二维码；仅显式开发配置允许模拟二维码。 */
    String createPaymentCode(String orderId, String description, int amount);

    /** 是否显式开启开发模拟支付。 */
    boolean isMockPaymentEnabled();

    /** 是否仅允许金币充值订单使用开发模拟支付。 */
    boolean isCoinRechargeMockEnabled();

    /**
     * 处理支付回调，必须同时传入微信签名请求头。
     */
    void handlePaymentCallback(String jsonData, java.util.Map<String, String> headers);

    /** 验签并解密微信支付/退款回调。 */
    String decryptCallback(String jsonData, java.util.Map<String, String> headers);

    /** 发起全额退款并返回微信退款单号。 */
    String refundOrder(String orderId, String refundNo, int refundAmount, int totalAmount, String reason);
    
    /**
     * 模拟支付（仅显式开发配置开启）
     */
    void mockPayment(String orderId);
}
