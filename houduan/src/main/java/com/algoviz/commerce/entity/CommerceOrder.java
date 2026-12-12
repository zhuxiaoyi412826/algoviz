package com.algoviz.commerce.entity;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class CommerceOrder {
    private Long id;
    private String orderId;
    private Long userId;
    private String itemType;
    private String itemId;
    private String itemName;
    private Integer originalAmount;
    private Integer promotionAmount;
    private Integer couponAmount;
    private Integer payAmount;
    private Integer coinAmount;
    private Long promotionId;
    private Long userCouponId;
    private Long groupId;
    private String paymentMethod;
    private String status;
    private LocalDateTime expiresAt;
    private LocalDateTime paidAt;
    private Integer refundAmount;
    private LocalDateTime refundedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
