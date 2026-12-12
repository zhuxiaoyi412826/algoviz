package com.algoviz.commerce.entity;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class MembershipPlan {
    private Long id;
    private String code;
    private String name;
    private Integer durationDays;
    private Integer priceCash;
    private Integer priceCoin;
    private String description;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
