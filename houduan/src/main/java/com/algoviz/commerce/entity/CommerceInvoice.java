package com.algoviz.commerce.entity;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class CommerceInvoice {
    private Long id;
    private String invoiceNo;
    private String orderId;
    private Long userId;
    private String title;
    private String taxNo;
    private String invoiceType;
    private Integer amount;
    private String email;
    private String status;
    private String fileUrl;
    private String rejectReason;
    private LocalDateTime appliedAt;
    private LocalDateTime handledAt;
}
