package com.algoviz.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class LearningPath {
    private Long id;
    private String title;
    private String subtitle;
    private String description;
    private String level;
    private String cover;
    private String tags;
    private Integer estimatedDays;
    private Integer problemCount;
    private Integer subscriberCount;
    private Integer sortOrder;
    private String status;
    private Integer isVip;
    private Integer priceCash;
    private Integer priceCoin;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
